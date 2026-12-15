package com.cinema.booking.catalog.service;

import com.cinema.booking.booking.enums.BookingStatus;
import com.cinema.booking.booking.repository.BookingSeatRepository;
import com.cinema.booking.catalog.dto.CreateScreenRequest;
import com.cinema.booking.catalog.dto.ScreenResponse;
import com.cinema.booking.catalog.dto.UpdateSeatRequest;
import com.cinema.booking.catalog.entity.Cinema;
import com.cinema.booking.catalog.entity.Screen;
import com.cinema.booking.catalog.entity.Seat;
import com.cinema.booking.catalog.enums.SeatType;
import com.cinema.booking.catalog.mapper.CatalogMapper;
import com.cinema.booking.catalog.repository.CinemaRepository;
import com.cinema.booking.catalog.repository.ScreenRepository;
import com.cinema.booking.catalog.repository.SeatRepository;
import com.cinema.booking.common.exception.BusinessException;
import com.cinema.booking.common.exception.ErrorCode;
import com.cinema.booking.report.service.AuditLogService;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ScreenSeatService {

    private static final List<BookingStatus> ACTIVE_BOOKING_STATUSES =
            List.of(BookingStatus.PENDING, BookingStatus.PAID);

    private final CinemaRepository cinemaRepository;
    private final ScreenRepository screenRepository;
    private final SeatRepository seatRepository;
    private final BookingSeatRepository bookingSeatRepository;
    private final CatalogMapper catalogMapper;
    private final AuditLogService auditLogService;
    private final Clock clock;

    @Transactional
    public ScreenResponse createScreenWithSeats(Long adminId, CreateScreenRequest request) {
        Cinema cinema = cinemaRepository
                .findById(request.cinemaId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Không tìm thấy rạp chiếu"));

        if (screenRepository.existsByCinemaIdAndNameIgnoreCase(cinema.getId(), request.name().trim())) {
            throw new BusinessException(ErrorCode.CONFLICT, "Tên phòng chiếu đã tồn tại trong rạp");
        }

        int totalSeats = request.rowsCount() * request.colsCount();
        Screen screen = Screen.builder()
                .cinema(cinema)
                .name(request.name().trim())
                .rowsCount(request.rowsCount())
                .colsCount(request.colsCount())
                .totalSeats(totalSeats)
                .active(true)
                .build();
        Screen savedScreen = screenRepository.save(screen);

        Set<String> vipRows = normalizeRows(request.vipRows());
        Set<String> coupleRows = normalizeRows(request.coupleRows());

        List<Seat> seats = new ArrayList<>(totalSeats);
        for (int r = 0; r < request.rowsCount(); r++) {
            String rowLabel = String.valueOf((char) ('A' + r));
            SeatType seatType = coupleRows.contains(rowLabel)
                    ? SeatType.COUPLE
                    : (vipRows.contains(rowLabel) ? SeatType.VIP : SeatType.STANDARD);
            for (int c = 1; c <= request.colsCount(); c++) {
                seats.add(Seat.builder()
                        .screen(savedScreen)
                        .rowLabel(rowLabel)
                        .colNumber(c)
                        .seatCode(rowLabel + c)
                        .seatType(seatType)
                        .active(true)
                        .build());
            }
        }
        seatRepository.saveAll(seats);

        auditLogService.record(
                adminId,
                "CREATE_SCREEN",
                "SCREEN",
                String.valueOf(savedScreen.getId()),
                savedScreen.getName() + " (" + totalSeats + " seats)");
        return catalogMapper.toScreenResponse(savedScreen);
    }

    @Transactional
    public Seat updateSeat(Long adminId, Long seatId, UpdateSeatRequest request) {
        Seat seat = seatRepository
                .findById(seatId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Không tìm thấy ghế"));

        if (Boolean.FALSE.equals(request.active()) && seat.isActive()) {
            boolean inUse = bookingSeatRepository.existsActiveFutureBookingForSeat(
                    seatId, Instant.now(clock), ACTIVE_BOOKING_STATUSES);
            if (inUse) {
                throw new BusinessException(
                        ErrorCode.SEAT_IN_USE,
                        "Không thể vô hiệu ghế đang nằm trong đơn đặt vé của suất chiếu tương lai");
            }
        }

        if (request.seatType() != null) {
            seat.setSeatType(request.seatType());
        }
        if (request.active() != null) {
            seat.setActive(request.active());
        }

        Seat saved = seatRepository.save(seat);
        Screen screen = saved.getScreen();
        screen.setTotalSeats((int) seatRepository.countByScreenIdAndActiveTrue(screen.getId()));
        screenRepository.save(screen);

        auditLogService.record(
                adminId,
                "UPDATE_SEAT",
                "SEAT",
                String.valueOf(seatId),
                "type=" + saved.getSeatType() + ",active=" + saved.isActive());
        return saved;
    }

    private Set<String> normalizeRows(List<String> rows) {
        if (rows == null || rows.isEmpty()) {
            return new HashSet<>();
        }
        return rows.stream().map(r -> r.trim().toUpperCase()).collect(Collectors.toSet());
    }
}
