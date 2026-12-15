package com.cinema.booking.payment.controller;

import com.cinema.booking.common.dto.ApiResponse;
import com.cinema.booking.payment.service.WebhookService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/payments/webhook")
@RequiredArgsConstructor
@Tag(name = "Payment - Webhook", description = "Nhận callback webhook thanh toán có xác thực HMAC")
public class WebhookController {

    private final WebhookService webhookService;

    @PostMapping("/{provider}")
    @Operation(summary = "Xử lý webhook từ cổng thanh toán")
    public ResponseEntity<ApiResponse<Map<String, Object>>> handleWebhook(
            @PathVariable String provider,
            @RequestBody String rawPayload,
            @RequestHeader(value = "X-Mock-Signature", required = false) String signature) {
        webhookService.handleWebhook(rawPayload, signature);
        return ResponseEntity.ok(ApiResponse.of(Map.of("received", true, "provider", provider)));
    }
}
