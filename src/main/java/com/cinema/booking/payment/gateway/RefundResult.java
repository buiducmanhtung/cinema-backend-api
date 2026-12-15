package com.cinema.booking.payment.gateway;

import java.time.Instant;

public record RefundResult(
        boolean success,
        String refundTxnRef,
        Instant refundedAt,
        String failureReason
) {
}
