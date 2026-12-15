package com.cinema.booking.payment.service;

import com.cinema.booking.booking.entity.Booking;
import com.cinema.booking.booking.enums.BookingStatus;
import com.cinema.booking.booking.repository.BookingRepository;
import com.cinema.booking.booking.repository.BookingSeatRepository;
import com.cinema.booking.common.exception.BusinessException;
import com.cinema.booking.common.exception.ErrorCode;
import com.cinema.booking.common.service.IdempotencyService;
import com.cinema.booking.notification.service.EmailService;
import com.cinema.booking.payment.dto.ManualRefundRequest;
import com.cinema.booking.payment.dto.PayBookingResponse;
import com.cinema.booking.payment.dto.PaymentResponse;
import com.cinema.booking.payment.dto.RefundResponse;
import com.cinema.booking.payment.entity.Payment;
import com.cinema.booking.payment.entity.Refund;
import com.cinema.booking.payment.enums.PaymentStatus;
import com.cinema.booking.payment.enums.RefundInitiator;
import com.cinema.booking.payment.enums.RefundStatus;
import com.cinema.booking.payment.gateway.PaymentGateway;
import com.cinema.booking.payment.gateway.PaymentInitRequest;
import com.cinema.booking.payment.gateway.PaymentInitResult;
import com.cinema.booking.payment.mapper.PaymentMapper;
import com.cinema.booking.payment.repository.PaymentRepository;
import com.cinema.booking.payment.repository.RefundRepository;
import com.cinema.booking.promotion.service.PromotionService;
import com.cinema.booking.report.service.AuditLogService;
import com.cinema.booking.ticket.repository.TicketRepository;
import com.cinema.booking.user.repository.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final BookingRepository bookingRepository;
    private final BookingSeatRepository bookingSeatRepository;
    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final TicketRepository ticketRepository;
    private final UserRepository userRepository;
    private final PaymentGateway paymentGateway;
    private final PromotionService promotionService;
    private final IdempotencyService idempotencyService;
    private final EmailService emailService;
    private final AuditLogService auditLogService;
    private final PaymentMapper paymentMapper;
    private final Clock clock;

    @Transactional
    public PayBookingResponse initiateBookingPayment(Long userId, Long bookingId, String idempotencyKey) {
        return idempotencyService.execute(
                idempotencyKey,
                userId,
                "POST:/api/v1/bookings/" + bookingId + "/pay",
                bookingId,
                PayBookingResponse.class,
                200,
                () -> doInitiatePayment(userId, bookingId));
    }

    private PayBookingResponse doInitiatePayment(Long userId, Long bookingId) {
        Instant now = Instant.now(clock);
        Booking booking = bookingRepository
                .findByIdAndUserId(bookingId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Không tìm thấy đơn đặt vé"));

        if (booking.getStatus() != BookingStatus.PENDING || !booking.getExpiresAt().isAfter(now)) {
            throw new BusinessException(ErrorCode.BOOKING_NOT_PAYABLE);
        }

        String txnRef = generateTxnRef();
        PaymentInitResult initResult;
        try {
            initResult = paymentGateway.initiatePayment(new PaymentInitRequest(
                    txnRef,
                    booking.getId(),
                    booking.getTotalAmount(),
                    booking.getExpiresAt(),
                    "Thanh toán đơn đặt vé " + booking.getBookingCode()));
        } catch (Exception ex) {
            log.error("Payment gateway error for booking {}", bookingId, ex);
            throw new BusinessException(ErrorCode.PAYMENT_GATEWAY_ERROR);
        }

        Payment payment = Payment.builder()
                .booking(booking)
                .txnRef(txnRef)
                .provider("MOCK")
                .amount(booking.getTotalAmount())
                .status(PaymentStatus.INITIATED)
                .paymentUrl(initResult.paymentUrl())
                .build();
        Payment saved = paymentRepository.save(payment);

        return new PayBookingResponse(
                saved.getId(),
                booking.getId(),
                saved.getTxnRef(),
                saved.getAmount(),
                saved.getPaymentUrl(),
                booking.getExpiresAt());
    }

    @Transactional(readOnly = true)
    public Page<PaymentResponse> listPaymentsByStatuses(Collection<PaymentStatus> statuses, Pageable pageable) {
        Collection<PaymentStatus> filter = (statuses == null || statuses.isEmpty())
                ? List.of(PaymentStatus.MISMATCH, PaymentStatus.DUPLICATE)
                : statuses;
        return paymentRepository
                .findByStatusInOrderByCreatedAtDesc(filter, pageable)
                .map(paymentMapper::toPaymentResponse);
    }

    @Transactional(readOnly = true)
    public Page<RefundResponse> listRefunds(Pageable pageable) {
        return refundRepository.findAllByOrderByCreatedAtDesc(pageable).map(paymentMapper::toRefundResponse);
    }

    /**
     * BR-CXL-04 / US-24: Admin manually marks a PAID or REFUND_REQUIRED booking as refunded.
     */
    @Transactional
    public RefundResponse manualRefund(Long adminId, Long bookingId, ManualRefundRequest request) {
        Instant now = Instant.now(clock);
        Booking booking = bookingRepository
                .findById(bookingId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Không tìm thấy đơn đặt vé"));

        if (booking.getStatus() != BookingStatus.PAID && booking.getStatus() != BookingStatus.REFUND_REQUIRED) {
            throw new BusinessException(
                    ErrorCode.BOOKING_NOT_CANCELLABLE,
                    "Chỉ có thể hoàn tiền thủ công cho đơn PAID hoặc REFUND_REQUIRED");
        }

        Payment successPayment = paymentRepository
                .findFirstByBookingIdAndStatusOrderByPaidAtDesc(bookingId, PaymentStatus.SUCCESS)
                .orElse(null);

        Refund refund = Refund.builder()
                .booking(booking)
                .payment(successPayment)
                .amount(booking.getTotalAmount())
                .status(RefundStatus.SUCCESS)
                .reason(request.reason().trim())
                .refundTxnRef("ADMIN-RFD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .initiatedBy(RefundInitiator.ADMIN)
                .initiatedByUser(userRepository.getReferenceById(adminId))
                .refundedAt(now)
                .build();
        Refund savedRefund = refundRepository.save(refund);

        booking.setStatus(BookingStatus.REFUNDED);
        booking.setCancelledAt(now);
        booking.setCancellationReason(request.reason().trim());
        bookingRepository.save(booking);

        ticketRepository.voidValidTicketsByBookingId(bookingId);

        if (booking.getShowtime().getStartTime().isAfter(now)) {
            bookingSeatRepository.deactivateByBookingId(bookingId);
            promotionService.releaseUsageForBooking(bookingId);
        }

        auditLogService.record(
                adminId,
                "MANUAL_REFUND",
                "BOOKING",
                String.valueOf(bookingId),
                "amount=" + booking.getTotalAmount() + ",reason=" + request.reason());

        emailService.sendRefundConfirmation(
                booking.getUser().getEmail(),
                booking.getBookingCode(),
                booking.getTotalAmount(),
                request.reason().trim());

        return paymentMapper.toRefundResponse(savedRefund);
    }

    private String generateTxnRef() {
        String datePart = LocalDate.now(clock).format(DateTimeFormatter.BASIC_ISO_DATE);
        return "TXN-" + datePart + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }
}
