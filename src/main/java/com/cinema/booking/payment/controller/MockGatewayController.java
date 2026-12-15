package com.cinema.booking.payment.controller;

import com.cinema.booking.common.dto.ApiResponse;
import com.cinema.booking.common.exception.BusinessException;
import com.cinema.booking.common.exception.ErrorCode;
import com.cinema.booking.payment.dto.MockPayRequest;
import com.cinema.booking.payment.dto.WebhookPayload;
import com.cinema.booking.payment.entity.Payment;
import com.cinema.booking.payment.enums.MockScenario;
import com.cinema.booking.payment.gateway.MockPaymentGateway;
import com.cinema.booking.payment.repository.PaymentRepository;
import com.cinema.booking.payment.service.WebhookService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("!prod")
@RequestMapping("/api/v1/mock-gateway")
@RequiredArgsConstructor
@Tag(name = "Payment - Mock Gateway", description = "Cổng thanh toán giả lập cho môi trường dev/test")
public class MockGatewayController {

    private final PaymentRepository paymentRepository;
    private final MockPaymentGateway mockPaymentGateway;
    private final WebhookService webhookService;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    @PostMapping("/pay")
    @Operation(summary = "Giả lập thanh toán và kích hoạt webhook theo kịch bản MockScenario")
    public ResponseEntity<ApiResponse<Map<String, Object>>> mockPay(@Valid @RequestBody MockPayRequest request) {
        MockScenario scenario = request.simulateScenario() != null ? request.simulateScenario() : MockScenario.SUCCESS;

        if (scenario == MockScenario.REFUND_FAILED) {
            mockPaymentGateway.setSimulateNextRefundFailure(true);
            return ResponseEntity.ok(ApiResponse.of(Map.of(
                    "txnRef", request.txnRef(),
                    "scenario", scenario.name(),
                    "message", "Đã bật giả lập lỗi hoàn tiền cho giao dịch hoàn tiền tiếp theo")));
        }

        if (scenario == MockScenario.REFUND_SUCCESS) {
            mockPaymentGateway.setSimulateNextRefundFailure(false);
            return ResponseEntity.ok(ApiResponse.of(Map.of(
                    "txnRef", request.txnRef(),
                    "scenario", scenario.name(),
                    "message", "Đã đặt lại giả lập hoàn tiền thành công")));
        }

        Payment payment = paymentRepository
                .findByTxnRef(request.txnRef())
                .orElseThrow(() -> new BusinessException(
                        ErrorCode.NOT_FOUND, "Không tìm thấy giao dịch " + request.txnRef()));

        String providerTxnId = "MOCK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Instant paidAt = Instant.now(clock);
        String status = (scenario == MockScenario.FAILED) ? "FAILED" : "SUCCESS";
        long amount = (scenario == MockScenario.AMOUNT_MISMATCH) ? payment.getAmount() + 1000L : payment.getAmount();

        mockPaymentGateway.recordMockStatus(payment.getTxnRef(), status, providerTxnId, amount, paidAt);

        WebhookPayload payload = new WebhookPayload(
                payment.getTxnRef(),
                payment.getBooking().getId(),
                amount,
                status,
                providerTxnId,
                paidAt);
        String rawPayload = serializePayload(payload);
        String signature = (scenario == MockScenario.INVALID_SIGNATURE)
                ? "invalid-signature"
                : mockPaymentGateway.signPayload(rawPayload);

        webhookService.handleWebhook(rawPayload, signature);
        if (scenario == MockScenario.DUPLICATE) {
            webhookService.handleWebhook(rawPayload, signature);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("txnRef", payment.getTxnRef());
        result.put("bookingId", payment.getBooking().getId());
        result.put("scenario", scenario.name());
        result.put("providerTxnId", providerTxnId);
        result.put("status", status);
        result.put("signature", signature);
        return ResponseEntity.ok(ApiResponse.of(result));
    }

    @PostMapping("/simulate-webhook")
    @Operation(summary = "Ký HMAC và gửi trực tiếp một payload webhook giả lập")
    public ResponseEntity<ApiResponse<Map<String, Object>>> simulateWebhook(
            @Valid @RequestBody WebhookPayload payload,
            @RequestParam(defaultValue = "false") boolean invalidSignature) {
        String rawPayload = serializePayload(payload);
        String signature = invalidSignature ? "invalid-signature" : mockPaymentGateway.signPayload(rawPayload);
        mockPaymentGateway.recordMockStatus(
                payload.txnRef(),
                payload.status(),
                payload.providerTxnId(),
                payload.amount(),
                payload.paidAt() != null ? payload.paidAt() : Instant.now(clock));

        webhookService.handleWebhook(rawPayload, signature);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("txnRef", payload.txnRef());
        result.put("bookingId", payload.bookingId());
        result.put("status", payload.status());
        result.put("signature", signature);
        return ResponseEntity.ok(ApiResponse.of(result));
    }

    private String serializePayload(WebhookPayload payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize mock webhook payload", e);
        }
    }
}
