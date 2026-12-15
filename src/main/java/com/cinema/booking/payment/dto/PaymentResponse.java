package com.cinema.booking.payment.dto;

import com.cinema.booking.payment.enums.PaymentStatus;
import java.time.Instant;

public record PaymentResponse(
        Long id,
        Long bookingId,
        String bookingCode,
        String txnRef,
        String provider,
        String providerTxnId,
        long amount,
        PaymentStatus status,
        Instant paidAt,
        Instant createdAt
) {
}
