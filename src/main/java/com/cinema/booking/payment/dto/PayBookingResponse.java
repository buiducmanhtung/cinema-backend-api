package com.cinema.booking.payment.dto;

import java.time.Instant;

public record PayBookingResponse(
        Long paymentId,
        Long bookingId,
        String txnRef,
        long amount,
        String paymentUrl,
        Instant expiresAt
) {
}
