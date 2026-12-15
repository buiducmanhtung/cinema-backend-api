package com.cinema.booking.payment.mapper;

import com.cinema.booking.payment.dto.PaymentResponse;
import com.cinema.booking.payment.dto.RefundResponse;
import com.cinema.booking.payment.entity.Payment;
import com.cinema.booking.payment.entity.Refund;
import org.springframework.stereotype.Component;

@Component
public class PaymentMapper {

    public PaymentResponse toPaymentResponse(Payment payment) {
        return new PaymentResponse(
                payment.getId(),
                payment.getBooking().getId(),
                payment.getBooking().getBookingCode(),
                payment.getTxnRef(),
                payment.getProvider(),
                payment.getProviderTxnId(),
                payment.getAmount(),
                payment.getStatus(),
                payment.getPaidAt(),
                payment.getCreatedAt());
    }

    public RefundResponse toRefundResponse(Refund refund) {
        return new RefundResponse(
                refund.getId(),
                refund.getBooking().getId(),
                refund.getBooking().getBookingCode(),
                refund.getPayment() != null ? refund.getPayment().getId() : null,
                refund.getAmount(),
                refund.getStatus(),
                refund.getReason(),
                refund.getRefundTxnRef(),
                refund.getInitiatedBy(),
                refund.getInitiatedByUser() != null ? refund.getInitiatedByUser().getId() : null,
                refund.getRefundedAt(),
                refund.getCreatedAt());
    }
}
