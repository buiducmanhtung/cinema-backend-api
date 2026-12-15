package com.cinema.booking.payment.controller;

import com.cinema.booking.auth.security.UserPrincipal;
import com.cinema.booking.common.dto.ApiResponse;
import com.cinema.booking.payment.dto.PayBookingResponse;
import com.cinema.booking.payment.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/bookings")
@PreAuthorize("hasRole('CUSTOMER')")
@RequiredArgsConstructor
@Tag(name = "Payment", description = "Khởi tạo thanh toán cho đơn đặt vé")
public class PaymentController {

    private final PaymentService paymentService;

    @PostMapping("/{id}/pay")
    @Operation(summary = "Khởi tạo giao dịch thanh toán cho đơn PENDING (hỗ trợ Idempotency-Key)")
    public ResponseEntity<ApiResponse<PayBookingResponse>> payBooking(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return ResponseEntity.ok(ApiResponse.of(
                paymentService.initiateBookingPayment(principal.getId(), id, idempotencyKey)));
    }
}
