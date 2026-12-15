package com.cinema.booking.payment.service;

import com.cinema.booking.booking.entity.Booking;
import com.cinema.booking.booking.entity.BookingSeat;
import com.cinema.booking.booking.enums.BookingStatus;
import com.cinema.booking.booking.repository.BookingRepository;
import com.cinema.booking.booking.repository.BookingSeatRepository;
import com.cinema.booking.common.exception.BusinessException;
import com.cinema.booking.common.exception.ErrorCode;
import com.cinema.booking.notification.service.EmailService;
import com.cinema.booking.payment.dto.WebhookPayload;
import com.cinema.booking.payment.entity.Payment;
import com.cinema.booking.payment.enums.PaymentStatus;
import com.cinema.booking.payment.gateway.PaymentGateway;
import com.cinema.booking.payment.repository.PaymentRepository;
import com.cinema.booking.ticket.entity.Ticket;
import com.cinema.booking.ticket.service.TicketService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class WebhookService {

    private final PaymentGateway paymentGateway;
    private final PaymentRepository paymentRepository;
    private final BookingRepository bookingRepository;
    private final BookingSeatRepository bookingSeatRepository;
    private final TicketService ticketService;
    private final EmailService emailService;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    /**
     * Implements SRS Section 5.3 & BR-PAY-03..08:
     * 1. Verify HMAC signature
     * 2. Lock payment by txn_ref for idempotency
     * 3. Handle FAILED, MISMATCH, DUPLICATE, on-time PAID, and late EXPIRED (reactivate or REFUND_REQUIRED)
     */
    @Transactional
    public void handleWebhook(String rawPayload, String signatureHeader) {
        if (!paymentGateway.verifyWebhookSignature(rawPayload, signatureHeader)) {
            log.warn("Rejected payment webhook due to invalid HMAC signature");
            throw new BusinessException(ErrorCode.INVALID_WEBHOOK_SIGNATURE);
        }

        WebhookPayload payload = parsePayload(rawPayload);
        Payment payment = paymentRepository
                .findByTxnRefForUpdate(payload.txnRef())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Không tìm thấy giao dịch " + payload.txnRef()));

        if (payment.getStatus() != PaymentStatus.INITIATED) {
            log.info("Idempotent webhook ignored for already processed txnRef={}", payload.txnRef());
            return;
        }

        payment.setRawPayload(rawPayload);
        payment.setProviderTxnId(payload.providerTxnId());

        if (!"SUCCESS".equalsIgnoreCase(payload.status())) {
            payment.setStatus(PaymentStatus.FAILED);
            paymentRepository.save(payment);
            return;
        }

        Booking booking = payment.getBooking();
        if (!booking.getId().equals(payload.bookingId()) || !booking.getTotalAmount().equals(payload.amount())) {
            payment.setStatus(PaymentStatus.MISMATCH);
            paymentRepository.save(payment);
            log.warn(
                    "Payment amount/booking mismatch for txnRef={}: expected booking={} amount={}, got booking={} amount={}",
                    payload.txnRef(),
                    booking.getId(),
                    booking.getTotalAmount(),
                    payload.bookingId(),
                    payload.amount());
            return;
        }

        Instant paidAt = payload.paidAt() != null ? payload.paidAt() : Instant.now(clock);
        payment.setPaidAt(paidAt);

        if (booking.getStatus() == BookingStatus.PAID) {
            payment.setStatus(PaymentStatus.DUPLICATE);
            paymentRepository.save(payment);
            log.warn("Duplicate successful payment txnRef={} for already PAID booking {}", payload.txnRef(), booking.getId());
            return;
        }

        if (booking.getStatus() == BookingStatus.PENDING && booking.getExpiresAt().isAfter(Instant.now(clock))) {
            completeBookingPayment(payment, booking, paidAt);
            return;
        }

        // Late payment (booking EXPIRED or past expiresAt): try to reactivate all seats atomically
        if (tryReactivateSeats(booking)) {
            completeBookingPayment(payment, booking, paidAt);
        } else {
            payment.setStatus(PaymentStatus.SUCCESS);
            paymentRepository.save(payment);
            booking.setStatus(BookingStatus.REFUND_REQUIRED);
            bookingRepository.save(booking);
            log.warn("Late payment txnRef={} could not reacquire seats for booking {}; marked REFUND_REQUIRED",
                    payload.txnRef(), booking.getId());
        }
    }

    private void completeBookingPayment(Payment payment, Booking booking, Instant paidAt) {
        payment.setStatus(PaymentStatus.SUCCESS);
        paymentRepository.save(payment);

        booking.setStatus(BookingStatus.PAID);
        booking.setPaidAt(paidAt);
        bookingRepository.save(booking);

        List<Ticket> tickets = ticketService.issueTicketsForBooking(booking);
        List<String> ticketCodes = tickets.stream().map(Ticket::getTicketCode).toList();

        emailService.sendBookingConfirmation(
                booking.getUser().getEmail(),
                booking.getBookingCode(),
                booking.getShowtime().getMovie().getTitle(),
                booking.getShowtime().getStartTime().toString(),
                booking.getTotalAmount(),
                ticketCodes);
    }

    private boolean tryReactivateSeats(Booking booking) {
        List<BookingSeat> seats = bookingSeatRepository.findByBookingId(booking.getId());
        try {
            for (BookingSeat seat : seats) {
                seat.setActive(true);
            }
            bookingSeatRepository.saveAllAndFlush(seats);
            return true;
        } catch (DataIntegrityViolationException ex) {
            for (BookingSeat seat : seats) {
                seat.setActive(false);
            }
            return false;
        }
    }

    private WebhookPayload parsePayload(String rawPayload) {
        try {
            return objectMapper.readValue(rawPayload, WebhookPayload.class);
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Payload webhook không hợp lệ");
        }
    }
}
