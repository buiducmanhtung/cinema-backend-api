package com.cinema.booking.payment.gateway;

import com.cinema.booking.common.util.HmacUtil;
import com.cinema.booking.config.BusinessProperties;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class MockPaymentGateway implements PaymentGateway {

    private final BusinessProperties properties;
    private final Clock clock;

    private final Map<String, PaymentQueryResult> mockLedger = new ConcurrentHashMap<>();
    private volatile boolean simulateNextRefundFailure = false;

    @Override
    public PaymentInitResult initiatePayment(PaymentInitRequest request) {
        String url = "/api/v1/mock-gateway/pay?txnRef=" + request.txnRef();
        mockLedger.put(
                request.txnRef(),
                new PaymentQueryResult(request.txnRef(), "PENDING", null, request.amount(), null));
        return new PaymentInitResult(request.txnRef(), url);
    }

    @Override
    public PaymentQueryResult queryTransaction(String txnRef) {
        return mockLedger.getOrDefault(
                txnRef, new PaymentQueryResult(txnRef, "PENDING", null, 0L, null));
    }

    @Override
    public RefundResult refund(String originalTxnRef, long amount, String reason) {
        String refundTxnRef = "RFD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        if (simulateNextRefundFailure || (reason != null && reason.contains("SIMULATE_REFUND_FAILED"))) {
            simulateNextRefundFailure = false;
            return new RefundResult(false, refundTxnRef, null, "Simulated mock gateway refund failure");
        }
        return new RefundResult(true, refundTxnRef, Instant.now(clock), null);
    }

    @Override
    public boolean verifyWebhookSignature(String rawPayload, String signatureHeader) {
        return HmacUtil.verifyHmacSha256Hex(
                rawPayload, properties.getPayment().getMockWebhookSecret(), signatureHeader);
    }

    public String signPayload(String rawPayload) {
        return HmacUtil.hmacSha256Hex(rawPayload, properties.getPayment().getMockWebhookSecret());
    }

    public void recordMockStatus(String txnRef, String status, String providerTxnId, long amount, Instant paidAt) {
        mockLedger.put(txnRef, new PaymentQueryResult(txnRef, status, providerTxnId, amount, paidAt));
    }

    public void setSimulateNextRefundFailure(boolean simulateNextRefundFailure) {
        this.simulateNextRefundFailure = simulateNextRefundFailure;
    }
}
