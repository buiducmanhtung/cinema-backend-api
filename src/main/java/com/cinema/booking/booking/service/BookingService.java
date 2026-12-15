package com.cinema.booking.booking.service;

import com.cinema.booking.booking.dto.BookingResponse;
import com.cinema.booking.booking.dto.CreateBookingRequest;
import com.cinema.booking.booking.entity.Booking;
import com.cinema.booking.booking.entity.BookingSeat;
import com.cinema.booking.booking.enums.BookingStatus;
import com.cinema.booking.booking.mapper.BookingMapper;
import com.cinema.booking.booking.repository.BookingRepository;
import com.cinema.booking.booking.repository.BookingSeatRepository;
import com.cinema.booking.catalog.entity.Seat;
import com.cinema.booking.catalog.entity.Showtime;
import com.cinema.booking.catalog.enums.ShowtimeStatus;
import com.cinema.booking.catalog.repository.SeatRepository;
import com.cinema.booking.catalog.repository.ShowtimeRepository;
import com.cinema.booking.catalog.service.SeatPricingService;
import com.cinema.booking.common.exception.BusinessException;
import com.cinema.booking.common.exception.ErrorCode;
import com.cinema.booking.common.service.IdempotencyService;
import com.cinema.booking.config.BusinessProperties;
import com.cinema.booking.payment.dto.RefundResponse;
import com.cinema.booking.payment.mapper.PaymentMapper;
import com.cinema.booking.payment.repository.RefundRepository;
import com.cinema.booking.promotion.entity.Promotion;
import com.cinema.booking.promotion.service.PromotionService;
import com.cinema.booking.ticket.dto.TicketResponse;
import com.cinema.booking.ticket.mapper.TicketMapper;
import com.cinema.booking.ticket.repository.TicketRepository;
import com.cinema.booking.user.entity.User;
import com.cinema.booking.user.repository.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class BookingService {

    private final BookingRepository bookingRepository;
    private final BookingSeatRepository bookingSeatRepository;
    private final ShowtimeRepository showtimeRepository;
    private final SeatRepository seatRepository;
    private final UserRepository userRepository;
    private final TicketRepository ticketRepository;
    private final RefundRepository refundRepository;
    private final HoldService holdService;
    private final SeatPricingService seatPricingService;
    private final PromotionService promotionService;
    private final IdempotencyService idempotencyService;
    private final BookingMapper bookingMapper;
    private final TicketMapper ticketMapper;
    private final PaymentMapper paymentMapper;
    private final BusinessProperties properties;
    private final Clock clock;

    @Transactional
    public BookingResponse createBooking(Long userId, CreateBookingRequest request, String idempotencyKey) {
        return idempotencyService.execute(
                idempotencyKey,
                userId,
                "POST:/api/v1/bookings",
                request,
                BookingResponse.class,
                201,
                () -> doCreateBooking(userId, request));
    }

    private BookingResponse doCreateBooking(Long userId, CreateBookingRequest request) {
        Instant now = Instant.now(clock);
        HoldService.HoldInfo hold = holdService
                .getHoldInfo(request.holdId())
                .orElseThrow(() -> new BusinessException(ErrorCode.HOLD_EXPIRED));

        if (!hold.userId().equals(userId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Không tìm thấy phiên giữ ghế");
        }
        if (!hold.expiresAt().isAfter(now)) {
            holdService.deleteHoldResources(hold);
            throw new BusinessException(ErrorCode.HOLD_EXPIRED);
        }

        long pendingCount = bookingRepository.countByUserIdAndStatus(userId, BookingStatus.PENDING);
        if (pendingCount >= properties.getBusiness().getMaxPendingBookings()) {
            throw new BusinessException(ErrorCode.TOO_MANY_PENDING_BOOKINGS);
        }

        Showtime showtime = showtimeRepository
                .findById(hold.showtimeId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Không tìm thấy suất chiếu"));
        if (showtime.getStatus() != ShowtimeStatus.SCHEDULED) {
            throw new BusinessException(ErrorCode.SHOWTIME_CLOSED);
        }

        User user = userRepository
                .findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));

        List<Seat> seats = seatRepository.findByScreenIdAndIdIn(showtime.getScreen().getId(), hold.seatIds());
        if (seats.size() != hold.seatIds().size() || seats.stream().anyMatch(s -> !s.isActive())) {
            throw new BusinessException(ErrorCode.SEAT_UNAVAILABLE);
        }

        long subtotal = 0L;
        List<BookingSeat> bookingSeats = new ArrayList<>(seats.size());
        for (Seat seat : seats) {
            long unitPrice = seatPricingService.calculateSeatPrice(showtime.getBasePrice(), seat.getSeatType());
            subtotal += unitPrice;
            bookingSeats.add(BookingSeat.builder()
                    .showtime(showtime)
                    .seat(seat)
                    .unitPrice(unitPrice)
                    .active(true)
                    .build());
        }

        Promotion appliedPromo = null;
        long discount = 0L;
        if (request.promotionCode() != null && !request.promotionCode().isBlank()) {
            PromotionService.AppliedPromotion result =
                    promotionService.reservePromotionForBooking(request.promotionCode(), user, subtotal);
            appliedPromo = result.promotion();
            discount = result.discountAmount();
        }

        Booking booking = Booking.builder()
                .bookingCode(generateBookingCode())
                .user(user)
                .showtime(showtime)
                .promotion(appliedPromo)
                .status(BookingStatus.PENDING)
                .subtotalAmount(subtotal)
                .discountAmount(discount)
                .totalAmount(subtotal - discount)
                .expiresAt(hold.expiresAt())
                .build();

        Booking savedBooking = bookingRepository.save(booking);
        for (BookingSeat bs : bookingSeats) {
            bs.setBooking(savedBooking);
        }

        try {
            bookingSeatRepository.saveAllAndFlush(bookingSeats);
        } catch (DataIntegrityViolationException ex) {
            throw new BusinessException(
                    ErrorCode.SEAT_UNAVAILABLE, "Một hoặc nhiều ghế đã được đặt bởi đơn khác");
        }

        if (appliedPromo != null) {
            promotionService.recordUsage(appliedPromo, user, savedBooking);
        }

        holdService.deleteHoldResources(hold);
        return bookingMapper.toResponse(savedBooking, bookingSeats, List.of(), List.of());
    }

    @Transactional
    public void cancelPendingBooking(Long userId, Long bookingId) {
        Booking booking = bookingRepository
                .findByIdAndUserId(bookingId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Không tìm thấy đơn đặt vé"));

        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new BusinessException(
                    ErrorCode.BOOKING_NOT_CANCELLABLE, "Chỉ có thể hủy trực tiếp đơn ở trạng thái PENDING");
        }

        booking.setStatus(BookingStatus.CANCELLED);
        booking.setCancelledAt(Instant.now(clock));
        booking.setCancellationReason("Khách hàng hủy đơn chưa thanh toán");
        bookingRepository.save(booking);

        bookingSeatRepository.deactivateByBookingId(bookingId);
        promotionService.releaseUsageForBooking(bookingId);
    }

    @Transactional(readOnly = true)
    public BookingResponse getMyBooking(Long userId, Long bookingId) {
        Booking booking = bookingRepository
                .findByIdAndUserId(bookingId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Không tìm thấy đơn đặt vé"));
        return buildDetailedResponse(booking);
    }

    @Transactional(readOnly = true)
    public Page<BookingResponse> listMyBookings(Long userId, BookingStatus status, Pageable pageable) {
        Page<Booking> page = (status != null)
                ? bookingRepository.findByUserIdAndStatusOrderByCreatedAtDesc(userId, status, pageable)
                : bookingRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable);
        return page.map(this::buildDetailedResponse);
    }

    @Transactional(readOnly = true)
    public Page<BookingResponse> listBookingsByStatusForAdmin(BookingStatus status, Pageable pageable) {
        return bookingRepository
                .findByStatusOrderByCreatedAtDesc(status, pageable)
                .map(this::buildDetailedResponse);
    }

    private BookingResponse buildDetailedResponse(Booking booking) {
        List<BookingSeat> seats = bookingSeatRepository.findByBookingId(booking.getId());
        List<TicketResponse> tickets = ticketRepository.findByBookingId(booking.getId()).stream()
                .map(ticketMapper::toResponse)
                .toList();
        List<RefundResponse> refunds = refundRepository.findByBookingIdOrderByCreatedAtDesc(booking.getId()).stream()
                .map(paymentMapper::toRefundResponse)
                .toList();
        return bookingMapper.toResponse(booking, seats, tickets, refunds);
    }

    private String generateBookingCode() {
        String datePart = LocalDate.now(clock).format(DateTimeFormatter.BASIC_ISO_DATE);
        return "BK-" + datePart + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
    }
}
