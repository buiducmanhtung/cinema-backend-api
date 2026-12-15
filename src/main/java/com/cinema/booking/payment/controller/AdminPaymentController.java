package com.cinema.booking.payment.controller;

import com.cinema.booking.auth.security.UserPrincipal;
import com.cinema.booking.booking.dto.BookingResponse;
import com.cinema.booking.booking.enums.BookingStatus;
import com.cinema.booking.booking.service.BookingService;
import com.cinema.booking.common.dto.ApiResponse;
import com.cinema.booking.common.util.PaginationUtil;
import com.cinema.booking.payment.dto.ManualRefundRequest;
import com.cinema.booking.payment.dto.PaymentResponse;
import com.cinema.booking.payment.dto.RefundResponse;
import com.cinema.booking.payment.enums.PaymentStatus;
import com.cinema.booking.payment.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Tag(name = "Admin - Payments & Refunds", description = "Tra cứu giao dịch thanh toán, hoàn tiền và xử lý đơn REFUND_REQUIRED")
public class AdminPaymentController {

    private final PaymentService paymentService;
    private final BookingService bookingService;

    @GetMapping("/payments")
    @Operation(summary = "Danh sách giao dịch thanh toán lọc theo trạng thái (mặc định MISMATCH, DUPLICATE)")
    public ResponseEntity<ApiResponse<List<PaymentResponse>>> listPayments(
            @RequestParam(required = false) List<PaymentStatus> statuses,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer limit) {
        Page<PaymentResponse> result =
                paymentService.listPaymentsByStatuses(statuses, PaginationUtil.toPageable(page, limit));
        return ResponseEntity.ok(ApiResponse.of(result.getContent(), PaginationUtil.toMeta(result)));
    }

    @GetMapping("/refunds")
    @Operation(summary = "Danh sách lịch sử hoàn tiền phân trang")
    public ResponseEntity<ApiResponse<List<RefundResponse>>> listRefunds(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer limit) {
        Page<RefundResponse> result = paymentService.listRefunds(PaginationUtil.toPageable(page, limit));
        return ResponseEntity.ok(ApiResponse.of(result.getContent(), PaginationUtil.toMeta(result)));
    }

    @GetMapping("/bookings")
    @Operation(summary = "Danh sách đơn đặt vé lọc theo trạng thái (mặc định REFUND_REQUIRED)")
    public ResponseEntity<ApiResponse<List<BookingResponse>>> listBookingsByStatus(
            @RequestParam(defaultValue = "REFUND_REQUIRED") BookingStatus status,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer limit) {
        Page<BookingResponse> result =
                bookingService.listBookingsByStatusForAdmin(status, PaginationUtil.toPageable(page, limit));
        return ResponseEntity.ok(ApiResponse.of(result.getContent(), PaginationUtil.toMeta(result)));
    }

    @PostMapping("/bookings/{id}/refund")
    @Operation(summary = "Hoàn tiền thủ công cho đơn PAID hoặc REFUND_REQUIRED")
    public ResponseEntity<ApiResponse<RefundResponse>> manualRefund(
            @AuthenticationPrincipal UserPrincipal admin,
            @PathVariable Long id,
            @Valid @RequestBody ManualRefundRequest request) {
        return ResponseEntity.ok(ApiResponse.of(paymentService.manualRefund(admin.getId(), id, request)));
    }
}
