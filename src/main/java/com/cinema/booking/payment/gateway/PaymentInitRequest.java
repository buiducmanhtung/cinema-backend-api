package com.cinema.booking.payment.gateway;

import java.time.Instant;

public record PaymentInitRequest(
        String txnRef,
        Long bookingId,
        long amount,
        Instant expiresAt,
        String description
) {
}
