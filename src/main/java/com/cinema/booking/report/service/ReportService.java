package com.cinema.booking.report.service;

import com.cinema.booking.booking.entity.Booking;
import com.cinema.booking.booking.enums.BookingStatus;
import com.cinema.booking.booking.repository.BookingRepository;
import com.cinema.booking.booking.repository.BookingSeatRepository;
import com.cinema.booking.catalog.entity.Showtime;
import com.cinema.booking.catalog.repository.SeatRepository;
import com.cinema.booking.catalog.repository.ShowtimeRepository;
import com.cinema.booking.common.exception.BusinessException;
import com.cinema.booking.common.exception.ErrorCode;
import com.cinema.booking.common.util.TimeZoneUtil;
import com.cinema.booking.report.dto.OccupancyItemResponse;
import com.cinema.booking.report.dto.RevenueItemResponse;
import com.cinema.booking.report.dto.RevenueReportResponse;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ReportService {

    private static final long MAX_REPORT_DAYS = 366;

    private final BookingRepository bookingRepository;
    private final BookingSeatRepository bookingSeatRepository;
    private final ShowtimeRepository showtimeRepository;
    private final SeatRepository seatRepository;

    @Transactional(readOnly = true)
    public RevenueReportResponse getRevenueReport(
            LocalDate from, LocalDate to, String groupBy, Long movieId, Long cinemaId) {
        validateDateRange(from, to);
        String effectiveGroupBy = (groupBy == null || groupBy.isBlank()) ? "day" : groupBy.toLowerCase();
        if (!List.of("day", "movie", "cinema").contains(effectiveGroupBy)) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR, "groupBy phải là một trong các giá trị: day, movie, cinema");
        }

        Instant fromInstant = TimeZoneUtil.startOfDayVietnam(from);
        Instant toInstant = TimeZoneUtil.startOfNextDayVietnam(to);

        List<Booking> paidBookings = bookingRepository.findPaidBookingsInPeriod(fromInstant, toInstant).stream()
                .filter(b -> movieId == null || b.getShowtime().getMovie().getId().equals(movieId))
                .filter(b -> cinemaId == null
                        || b.getShowtime().getScreen().getCinema().getId().equals(cinemaId))
                .toList();

        Map<String, Accumulator> grouped = new HashMap<>();
        long totalRevenue = 0;
        long totalBookings = 0;
        long totalTickets = 0;

        for (Booking booking : paidBookings) {
            long seatCount = bookingSeatRepository.findByBookingId(booking.getId()).size();
            String key;
            String label;
            switch (effectiveGroupBy) {
                case "movie" -> {
                    key = String.valueOf(booking.getShowtime().getMovie().getId());
                    label = booking.getShowtime().getMovie().getTitle();
                }
                case "cinema" -> {
                    key = String.valueOf(booking.getShowtime().getScreen().getCinema().getId());
                    label = booking.getShowtime().getScreen().getCinema().getName();
                }
                default -> {
                    LocalDate paidDate = TimeZoneUtil.toVietnamDate(booking.getPaidAt());
                    key = paidDate.toString();
                    label = paidDate.toString();
                }
            }
            grouped.computeIfAbsent(key, k -> new Accumulator(key, label))
                    .add(booking.getTotalAmount(), seatCount);

            totalRevenue += booking.getTotalAmount();
            totalBookings++;
            totalTickets += seatCount;
        }

        List<RevenueItemResponse> items = grouped.values().stream()
                .map(Accumulator::toResponse)
                .sorted("day".equals(effectiveGroupBy)
                        ? Comparator.comparing(RevenueItemResponse::key)
                        : Comparator.comparingLong(RevenueItemResponse::revenue).reversed())
                .toList();

        return new RevenueReportResponse(from, to, effectiveGroupBy, totalRevenue, totalBookings, totalTickets, items);
    }

    @Transactional(readOnly = true)
    public List<OccupancyItemResponse> getOccupancyReport(LocalDate from, LocalDate to, Long cinemaId, Long movieId) {
        validateDateRange(from, to);
        Instant fromInstant = TimeZoneUtil.startOfDayVietnam(from);
        Instant toInstant = TimeZoneUtil.startOfNextDayVietnam(to);

        List<Showtime> showtimes = showtimeRepository.findOpenShowtimes(
                movieId, cinemaId, fromInstant, toInstant, Instant.EPOCH);

        return showtimes.stream()
                .map(s -> {
                    long sold = bookingSeatRepository.countByShowtimeIdAndBookingStatus(s.getId(), BookingStatus.PAID);
                    long capacity = seatRepository.countByScreenIdAndActiveTrue(s.getScreen().getId());
                    double rate = capacity == 0 ? 0.0 : Math.round((sold * 10000.0) / capacity) / 100.0;
                    return new OccupancyItemResponse(
                            s.getId(),
                            s.getMovie().getId(),
                            s.getMovie().getTitle(),
                            s.getScreen().getCinema().getId(),
                            s.getScreen().getCinema().getName(),
                            s.getScreen().getName(),
                            s.getStartTime(),
                            sold,
                            capacity,
                            rate);
                })
                .toList();
    }

    private void validateDateRange(LocalDate from, LocalDate to) {
        if (from == null || to == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Tham số from và to là bắt buộc");
        }
        if (from.isAfter(to)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Ngày bắt đầu không được lớn hơn ngày kết thúc");
        }
        if (ChronoUnit.DAYS.between(from, to) > MAX_REPORT_DAYS) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Khoảng thời gian báo cáo tối đa 366 ngày");
        }
    }

    private static final class Accumulator {
        private final String key;
        private final String label;
        private long revenue;
        private long bookings;
        private long tickets;

        private Accumulator(String key, String label) {
            this.key = key;
            this.label = label;
        }

        private void add(long amount, long seatCount) {
            this.revenue += amount;
            this.bookings++;
            this.tickets += seatCount;
        }

        private RevenueItemResponse toResponse() {
            return new RevenueItemResponse(key, label, revenue, bookings, tickets);
        }
    }
}
