package com.cinema.booking.payment.dto;

import com.cinema.booking.payment.enums.RefundInitiator;
import com.cinema.booking.payment.enums.RefundStatus;
import java.time.Instant;

public record RefundResponse(
        Long id,
        Long bookingId,
        String bookingCode,
        Long paymentId,
        long amount,
        RefundStatus status,
        String reason,
        String refundTxnRef,
        RefundInitiator initiatedBy,
        Long initiatedByUserId,
        Instant refundedAt,
        Instant createdAt
) {
}
