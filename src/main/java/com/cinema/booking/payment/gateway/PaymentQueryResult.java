package com.cinema.booking.payment.gateway;

import java.time.Instant;

public record PaymentQueryResult(
        String txnRef,
        String status,
        String providerTxnId,
        long amount,
        Instant paidAt
) {
}
