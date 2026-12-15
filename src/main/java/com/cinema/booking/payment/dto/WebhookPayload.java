package com.cinema.booking.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public record WebhookPayload(
        @NotBlank String txnRef,
        @NotNull Long bookingId,
        @NotNull Long amount,
        @NotBlank String status,
        String providerTxnId,
        Instant paidAt
) {
}
