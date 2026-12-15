package com.cinema.booking.booking.service;

import com.cinema.booking.booking.dto.CancelBookingRequest;
import com.cinema.booking.booking.dto.CancelBookingResponse;
import com.cinema.booking.booking.entity.Booking;
import com.cinema.booking.booking.enums.BookingStatus;
import com.cinema.booking.booking.repository.BookingRepository;
import com.cinema.booking.booking.repository.BookingSeatRepository;
import com.cinema.booking.common.exception.BusinessException;
import com.cinema.booking.common.exception.ErrorCode;
import com.cinema.booking.common.service.IdempotencyService;
import com.cinema.booking.common.util.TimeZoneUtil;
import com.cinema.booking.config.BusinessProperties;
import com.cinema.booking.notification.service.EmailService;
import com.cinema.booking.payment.entity.Payment;
import com.cinema.booking.payment.entity.Refund;
import com.cinema.booking.payment.enums.PaymentStatus;
import com.cinema.booking.payment.enums.RefundInitiator;
import com.cinema.booking.payment.enums.RefundStatus;
import com.cinema.booking.payment.gateway.PaymentGateway;
import com.cinema.booking.payment.gateway.RefundResult;
import com.cinema.booking.payment.mapper.PaymentMapper;
import com.cinema.booking.payment.repository.PaymentRepository;
import com.cinema.booking.payment.repository.RefundRepository;
import com.cinema.booking.promotion.service.PromotionService;
import com.cinema.booking.ticket.enums.TicketStatus;
import com.cinema.booking.ticket.repository.TicketRepository;
import com.cinema.booking.user.repository.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class CancellationService {

    private final BookingRepository bookingRepository;
    private final BookingSeatRepository bookingSeatRepository;
    private final TicketRepository ticketRepository;
    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final UserRepository userRepository;
    private final PaymentGateway paymentGateway;
    private final PromotionService promotionService;
    private final IdempotencyService idempotencyService;
    private final EmailService emailService;
    private final PaymentMapper paymentMapper;
    private final BusinessProperties properties;
    private final Clock clock;

    /**
     * BR-CXL-02, BR-CXL-03 & US-35:
     * Customer self-cancels a PAID booking >= 2 hours before showtime, no USED ticket,
     * max 3 PAID self-cancellations per Vietnam calendar month, 100% refund.
     */
    @Transactional
    public CancelBookingResponse cancelPaidBooking(
            Long userId, Long bookingId, CancelBookingRequest request, String idempotencyKey) {
        return idempotencyService.execute(
                idempotencyKey,
                userId,
                "POST:/api/v1/bookings/" + bookingId + "/cancel",
                request,
                CancelBookingResponse.class,
                200,
                () -> doCancelPaidBooking(userId, bookingId, request));
    }

    private CancelBookingResponse doCancelPaidBooking(
            Long userId, Long bookingId, CancelBookingRequest request) {
        Instant now = Instant.now(clock);
        Booking booking = bookingRepository
                .findByIdAndUserId(bookingId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Không tìm thấy đơn đặt vé"));

        if (booking.getStatus() != BookingStatus.PAID) {
            throw new BusinessException(
                    ErrorCode.BOOKING_NOT_CANCELLABLE, "Chỉ có thể tự hủy hoàn tiền với đơn ở trạng thái PAID");
        }

        Instant latestCancelTime = booking.getShowtime().getStartTime()
                .minus(properties.getBusiness().getCancelPaidBeforeMinutes(), ChronoUnit.MINUTES);
        if (now.isAfter(latestCancelTime)) {
            throw new BusinessException(ErrorCode.CANCELLATION_WINDOW_CLOSED);
        }

        if (ticketRepository.existsByBookingIdAndStatus(bookingId, TicketStatus.USED)) {
            throw new BusinessException(ErrorCode.TICKET_ALREADY_USED);
        }

        Instant monthStart = TimeZoneUtil.startOfCurrentMonthVietnam(now);
        Instant monthEnd = TimeZoneUtil.startOfNextMonthVietnam(now);
        long cancelsThisMonth = refundRepository
                .countByInitiatedByUserIdAndInitiatedByAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
                        userId, RefundInitiator.CUSTOMER, monthStart, monthEnd);
        if (cancelsThisMonth >= properties.getBusiness().getMaxPaidCancelsPerMonth()) {
            throw new BusinessException(ErrorCode.CANCEL_LIMIT_EXCEEDED);
        }

        Payment successPayment = paymentRepository
                .findFirstByBookingIdAndStatusOrderByPaidAtDesc(bookingId, PaymentStatus.SUCCESS)
                .orElse(null);
        String originalTxnRef = successPayment != null ? successPayment.getTxnRef() : booking.getBookingCode();

        RefundResult gatewayResult;
        try {
            gatewayResult = paymentGateway.refund(originalTxnRef, booking.getTotalAmount(), request.reason());
        } catch (Exception ex) {
            log.error("Payment gateway refund failed for booking {}", bookingId, ex);
            gatewayResult = new RefundResult(false, null, null, ex.getMessage());
        }

        Refund refund = Refund.builder()
                .booking(booking)
                .payment(successPayment)
                .amount(booking.getTotalAmount())
                .status(gatewayResult.success() ? RefundStatus.SUCCESS : RefundStatus.FAILED)
                .reason(request.reason().trim())
                .refundTxnRef(gatewayResult.refundTxnRef())
                .initiatedBy(RefundInitiator.CUSTOMER)
                .initiatedByUser(userRepository.getReferenceById(userId))
                .refundedAt(gatewayResult.success()
                        ? (gatewayResult.refundedAt() != null ? gatewayResult.refundedAt() : now)
                        : null)
                .build();
        Refund savedRefund = refundRepository.save(refund);

        // Always void tickets and release seats immediately
        ticketRepository.voidValidTicketsByBookingId(bookingId);
        bookingSeatRepository.deactivateByBookingId(bookingId);

        booking.setCancelledAt(now);
        booking.setCancellationReason(request.reason().trim());

        if (gatewayResult.success()) {
            booking.setStatus(BookingStatus.REFUNDED);
            bookingRepository.save(booking);
            promotionService.releaseUsageForBooking(bookingId);
            emailService.sendRefundConfirmation(
                    booking.getUser().getEmail(),
                    booking.getBookingCode(),
                    booking.getTotalAmount(),
                    request.reason().trim());
            return new CancelBookingResponse(
                    booking.getId(),
                    booking.getBookingCode(),
                    BookingStatus.REFUNDED,
                    paymentMapper.toRefundResponse(savedRefund),
                    "Hủy đơn và hoàn tiền 100% thành công");
        } else {
            booking.setStatus(BookingStatus.REFUND_REQUIRED);
            bookingRepository.save(booking);
            log.warn("Refund failed for booking {}; escalated to REFUND_REQUIRED for Admin", bookingId);
            return new CancelBookingResponse(
                    booking.getId(),
                    booking.getBookingCode(),
                    BookingStatus.REFUND_REQUIRED,
                    paymentMapper.toRefundResponse(savedRefund),
                    "Đơn đã được hủy và nhả ghế; giao dịch hoàn tiền đang chờ Admin xử lý thủ công");
        }
    }
}
