package com.cinema.booking.payment.job;

import com.cinema.booking.config.BusinessProperties;
import com.cinema.booking.payment.dto.WebhookPayload;
import com.cinema.booking.payment.entity.Payment;
import com.cinema.booking.payment.enums.PaymentStatus;
import com.cinema.booking.payment.gateway.MockPaymentGateway;
import com.cinema.booking.payment.gateway.PaymentGateway;
import com.cinema.booking.payment.gateway.PaymentQueryResult;
import com.cinema.booking.payment.repository.PaymentRepository;
import com.cinema.booking.payment.service.WebhookService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentReconciliationJob {

    private final PaymentRepository paymentRepository;
    private final PaymentGateway paymentGateway;
    private final WebhookService webhookService;
    private final ObjectMapper objectMapper;
    private final BusinessProperties properties;
    private final Clock clock;

    /**
     * FR-PAY-05: Query INITIATED payments older than 5 minutes when webhook never arrived.
     */
    @Scheduled(fixedDelayString = "120000")
    public void reconcileStalePayments() {
        Instant threshold = Instant.now(clock)
                .minus(properties.getPayment().getReconcileAfterMinutes(), ChronoUnit.MINUTES);
        List<Payment> stalePayments =
                paymentRepository.findByStatusAndCreatedAtBefore(PaymentStatus.INITIATED, threshold);

        for (Payment payment : stalePayments) {
            try {
                PaymentQueryResult result = paymentGateway.queryTransaction(payment.getTxnRef());
                if ("SUCCESS".equalsIgnoreCase(result.status()) || "FAILED".equalsIgnoreCase(result.status())) {
                    WebhookPayload synthetic = new WebhookPayload(
                            payment.getTxnRef(),
                            payment.getBooking().getId(),
                            result.amount() > 0 ? result.amount() : payment.getAmount(),
                            result.status(),
                            result.providerTxnId(),
                            result.paidAt());
                    String raw = objectMapper.writeValueAsString(synthetic);
                    String sig = (paymentGateway instanceof MockPaymentGateway mock)
                            ? mock.signPayload(raw)
                            : "";
                    webhookService.handleWebhook(raw, sig);
                }
            } catch (Exception ex) {
                log.warn("Reconciliation failed for txnRef={}: {}", payment.getTxnRef(), ex.getMessage());
            }
        }
    }
}
