package com.cinema.booking.payment.gateway;

public record PaymentInitResult(
        String txnRef,
        String paymentUrl
) {
}
