package com.cinema.booking.catalog.service;

import com.cinema.booking.booking.entity.Booking;
import com.cinema.booking.booking.entity.BookingSeat;
import com.cinema.booking.booking.enums.BookingStatus;
import com.cinema.booking.booking.repository.BookingRepository;
import com.cinema.booking.booking.repository.BookingSeatRepository;
import com.cinema.booking.catalog.dto.SeatItemResponse;
import com.cinema.booking.catalog.dto.SeatMapResponse;
import com.cinema.booking.catalog.dto.ShowtimeRequest;
import com.cinema.booking.catalog.dto.ShowtimeResponse;
import com.cinema.booking.catalog.entity.Movie;
import com.cinema.booking.catalog.entity.Screen;
import com.cinema.booking.catalog.entity.Seat;
import com.cinema.booking.catalog.entity.Showtime;
import com.cinema.booking.catalog.enums.MovieStatus;
import com.cinema.booking.catalog.enums.ShowtimeStatus;
import com.cinema.booking.catalog.mapper.CatalogMapper;
import com.cinema.booking.catalog.repository.MovieRepository;
import com.cinema.booking.catalog.repository.ScreenRepository;
import com.cinema.booking.catalog.repository.SeatRepository;
import com.cinema.booking.catalog.repository.ShowtimeRepository;
import com.cinema.booking.common.exception.BusinessException;
import com.cinema.booking.common.exception.ErrorCode;
import com.cinema.booking.common.util.TimeZoneUtil;
import com.cinema.booking.config.BusinessProperties;
import com.cinema.booking.report.service.AuditLogService;
import com.cinema.booking.ticket.repository.TicketRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ShowtimeService {

    private static final List<BookingStatus> ACTIVE_BOOKING_STATUSES =
            List.of(BookingStatus.PENDING, BookingStatus.PAID);

    private final ShowtimeRepository showtimeRepository;
    private final MovieRepository movieRepository;
    private final ScreenRepository screenRepository;
    private final SeatRepository seatRepository;
    private final BookingRepository bookingRepository;
    private final BookingSeatRepository bookingSeatRepository;
    private final TicketRepository ticketRepository;
    private final SeatPricingService seatPricingService;
    private final CatalogMapper catalogMapper;
    private final AuditLogService auditLogService;
    private final StringRedisTemplate redisTemplate;
    private final BusinessProperties properties;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<ShowtimeResponse> listOpenShowtimes(Long movieId, Long cinemaId, LocalDate date) {
        Instant now = Instant.now(clock);
        Instant openCutoff = now.plus(properties.getBusiness().getBookingCloseBeforeMinutes(), ChronoUnit.MINUTES);
        LocalDate targetDate = date != null ? date : TimeZoneUtil.toVietnamDate(now);
        Instant fromTime = TimeZoneUtil.startOfDayVietnam(targetDate);
        Instant toTime = TimeZoneUtil.startOfNextDayVietnam(targetDate);

        return showtimeRepository.findOpenShowtimes(movieId, cinemaId, fromTime, toTime, openCutoff).stream()
                .map(s -> {
                    long capacity = seatRepository.countByScreenIdAndActiveTrue(s.getScreen().getId());
                    long reserved = bookingSeatRepository.countByShowtimeIdAndActiveTrue(s.getId());
                    return catalogMapper.toShowtimeResponse(s, Math.max(0, capacity - reserved));
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public SeatMapResponse getSeatMap(Long showtimeId, Long currentUserId) {
        Showtime showtime = showtimeRepository
                .findById(showtimeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Không tìm thấy suất chiếu"));

        Screen screen = showtime.getScreen();
        List<Seat> seats = seatRepository.findByScreenIdOrderByRowLabelAscColNumberAsc(screen.getId());
        List<BookingSeat> activeBookingSeats = bookingSeatRepository.findByShowtimeIdAndActiveTrue(showtimeId);

        Map<Long, BookingSeat> bookingSeatBySeatId = new HashMap<>();
        for (BookingSeat bs : activeBookingSeats) {
            bookingSeatBySeatId.put(bs.getSeat().getId(), bs);
        }

        List<String> redisKeys = seats.stream()
                .map(seat -> holdSeatKey(showtimeId, seat.getId()))
                .toList();
        List<String> redisHoldOwners = redisTemplate.opsForValue().multiGet(redisKeys);

        List<SeatItemResponse> seatItems = new java.util.ArrayList<>(seats.size());
        for (int i = 0; i < seats.size(); i++) {
            Seat seat = seats.get(i);
            long price = seatPricingService.calculateSeatPrice(showtime.getBasePrice(), seat.getSeatType());

            String status;
            boolean heldByMe = false;

            if (!seat.isActive()) {
                status = "UNAVAILABLE";
            } else {
                BookingSeat bs = bookingSeatBySeatId.get(seat.getId());
                if (bs != null) {
                    Booking booking = bs.getBooking();
                    if (booking.getStatus() == BookingStatus.PAID) {
                        status = "SOLD";
                    } else {
                        status = "HELD";
                        heldByMe = currentUserId != null && booking.getUser().getId().equals(currentUserId);
                    }
                } else {
                    String holdOwner = (redisHoldOwners != null && i < redisHoldOwners.size())
                            ? redisHoldOwners.get(i)
                            : null;
                    if (holdOwner != null) {
                        status = "HELD";
                        heldByMe = currentUserId != null && holdOwner.equals(String.valueOf(currentUserId));
                    } else {
                        status = "AVAILABLE";
                    }
                }
            }

            seatItems.add(new SeatItemResponse(
                    seat.getId(),
                    seat.getRowLabel(),
                    seat.getColNumber(),
                    seat.getSeatCode(),
                    seat.getSeatType(),
                    price,
                    status,
                    heldByMe));
        }

        return new SeatMapResponse(
                showtime.getId(),
                screen.getId(),
                screen.getName(),
                screen.getRowsCount(),
                screen.getColsCount(),
                showtime.getBasePrice(),
                showtime.getStartTime(),
                seatItems);
    }

    @Transactional
    @CacheEvict(value = "showtimes", allEntries = true)
    public ShowtimeResponse createShowtime(Long adminId, ShowtimeRequest request) {
        Movie movie = movieRepository
                .findByIdAndDeletedAtIsNull(request.movieId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Không tìm thấy phim"));
        if (movie.getStatus() == MovieStatus.ENDED) {
            throw new BusinessException(ErrorCode.CONFLICT, "Không thể tạo suất chiếu cho phim đã kết thúc (ENDED)");
        }

        Screen screen = screenRepository
                .findById(request.screenId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Không tìm thấy phòng chiếu"));

        Instant endTime = calculateEndTime(request.startTime(), movie.getDurationMinutes());
        List<Showtime> overlaps = showtimeRepository.findOverlappingShowtimes(
                screen.getId(), request.startTime(), endTime, null);
        if (!overlaps.isEmpty()) {
            throw new BusinessException(
                    ErrorCode.SHOWTIME_OVERLAP,
                    "Suất chiếu bị trùng giờ với suất hiện có trong phòng " + screen.getName());
        }

        Showtime showtime = Showtime.builder()
                .movie(movie)
                .screen(screen)
                .startTime(request.startTime())
                .endTime(endTime)
                .basePrice(request.basePrice())
                .format(request.format())
                .languageType(request.languageType())
                .status(ShowtimeStatus.SCHEDULED)
                .build();
        Showtime saved = showtimeRepository.save(showtime);
        auditLogService.record(
                adminId, "CREATE_SHOWTIME", "SHOWTIME", String.valueOf(saved.getId()), "start=" + saved.getStartTime());
        return catalogMapper.toShowtimeResponse(saved, (long) screen.getTotalSeats());
    }

    @Transactional
    @CacheEvict(value = "showtimes", allEntries = true)
    public ShowtimeResponse updateShowtime(Long adminId, Long showtimeId, ShowtimeRequest request) {
        Showtime showtime = showtimeRepository
                .findById(showtimeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Không tìm thấy suất chiếu"));

        if (bookingRepository.existsByShowtimeIdAndStatusIn(showtimeId, ACTIVE_BOOKING_STATUSES)) {
            throw new BusinessException(ErrorCode.SHOWTIME_HAS_BOOKINGS);
        }

        Movie movie = movieRepository
                .findByIdAndDeletedAtIsNull(request.movieId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Không tìm thấy phim"));
        if (movie.getStatus() == MovieStatus.ENDED) {
            throw new BusinessException(ErrorCode.CONFLICT, "Không thể gán suất chiếu cho phim ENDED");
        }

        Screen screen = screenRepository
                .findById(request.screenId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Không tìm thấy phòng chiếu"));

        Instant endTime = calculateEndTime(request.startTime(), movie.getDurationMinutes());
        List<Showtime> overlaps = showtimeRepository.findOverlappingShowtimes(
                screen.getId(), request.startTime(), endTime, showtimeId);
        if (!overlaps.isEmpty()) {
            throw new BusinessException(ErrorCode.SHOWTIME_OVERLAP);
        }

        showtime.setMovie(movie);
        showtime.setScreen(screen);
        showtime.setStartTime(request.startTime());
        showtime.setEndTime(endTime);
        showtime.setBasePrice(request.basePrice());
        showtime.setFormat(request.format());
        showtime.setLanguageType(request.languageType());

        Showtime saved = showtimeRepository.save(showtime);
        auditLogService.record(
                adminId,
                "UPDATE_SHOWTIME",
                "SHOWTIME",
                String.valueOf(showtimeId),
                "basePrice=" + saved.getBasePrice());
        return catalogMapper.toShowtimeResponse(saved, (long) screen.getTotalSeats());
    }

    @Transactional
    @CacheEvict(value = "showtimes", allEntries = true)
    public void cancelShowtime(Long adminId, Long showtimeId, String reason) {
        Showtime showtime = showtimeRepository
                .findById(showtimeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Không tìm thấy suất chiếu"));

        if (showtime.getStatus() == ShowtimeStatus.CANCELLED) {
            return;
        }

        Instant now = Instant.now(clock);
        showtime.setStatus(ShowtimeStatus.CANCELLED);
        showtimeRepository.save(showtime);

        List<Booking> affectedBookings =
                bookingRepository.findByShowtimeIdAndStatusIn(showtimeId, ACTIVE_BOOKING_STATUSES);
        for (Booking booking : affectedBookings) {
            if (booking.getStatus() == BookingStatus.PENDING) {
                booking.setStatus(BookingStatus.CANCELLED);
                booking.setCancelledAt(now);
                booking.setCancellationReason("Suất chiếu bị hủy: " + reason);
                bookingSeatRepository.deactivateByBookingId(booking.getId());
            } else if (booking.getStatus() == BookingStatus.PAID) {
                booking.setStatus(BookingStatus.REFUND_REQUIRED);
                booking.setCancelledAt(now);
                booking.setCancellationReason("Suất chiếu bị hủy: " + reason);
                ticketRepository.voidValidTicketsByBookingId(booking.getId());
                bookingSeatRepository.deactivateByBookingId(booking.getId());
            }
            bookingRepository.save(booking);
        }

        auditLogService.record(
                adminId,
                "CANCEL_SHOWTIME",
                "SHOWTIME",
                String.valueOf(showtimeId),
                "affectedBookings=" + affectedBookings.size() + ",reason=" + reason);
    }

    public Instant calculateEndTime(Instant startTime, int movieDurationMinutes) {
        return startTime.plus(
                (long) movieDurationMinutes + properties.getBusiness().getCleanupMinutes(), ChronoUnit.MINUTES);
    }

    public static String holdSeatKey(Long showtimeId, Long seatId) {
        return "hold:" + showtimeId + ":" + seatId;
    }
}
