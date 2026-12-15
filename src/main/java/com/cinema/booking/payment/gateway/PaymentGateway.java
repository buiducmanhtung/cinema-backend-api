package com.cinema.booking.payment.gateway;

public interface PaymentGateway {

    PaymentInitResult initiatePayment(PaymentInitRequest request);

    PaymentQueryResult queryTransaction(String txnRef);

    RefundResult refund(String originalTxnRef, long amount, String reason);

    boolean verifyWebhookSignature(String rawPayload, String signatureHeader);
}
