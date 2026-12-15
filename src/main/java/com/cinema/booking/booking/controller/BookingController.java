package com.cinema.booking.booking.controller;

import com.cinema.booking.auth.security.UserPrincipal;
import com.cinema.booking.booking.dto.BookingResponse;
import com.cinema.booking.booking.dto.CancelBookingRequest;
import com.cinema.booking.booking.dto.CancelBookingResponse;
import com.cinema.booking.booking.dto.CreateBookingRequest;
import com.cinema.booking.booking.enums.BookingStatus;
import com.cinema.booking.booking.service.BookingService;
import com.cinema.booking.booking.service.CancellationService;
import com.cinema.booking.common.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/bookings")
@PreAuthorize("hasRole('CUSTOMER')")
@RequiredArgsConstructor
@Tag(name = "Booking", description = "Tạo đơn đặt vé, xem chi tiết và hủy đơn")
public class BookingController {

    private final BookingService bookingService;
    private final CancellationService cancellationService;

    @PostMapping
    @Operation(summary = "Tạo đơn đặt vé từ phiên giữ ghế (hỗ trợ Idempotency-Key)")
    public ResponseEntity<ApiResponse<BookingResponse>> createBooking(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody CreateBookingRequest request) {
        BookingResponse response = bookingService.createBooking(principal.getId(), request, idempotencyKey);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.of(response));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Xem chi tiết đơn đặt vé của tôi")
    public ResponseEntity<ApiResponse<BookingResponse>> getBooking(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.of(bookingService.getMyBooking(principal.getId(), id)));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Hủy đơn đặt vé đang ở trạng thái PENDING")
    public ResponseEntity<Void> cancelPendingBooking(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id) {
        bookingService.cancelPendingBooking(principal.getId(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "Tự hủy đơn đã thanh toán (PAID) và hoàn tiền 100% (200 REFUNDED / 202 REFUND_REQUIRED)")
    public ResponseEntity<ApiResponse<CancelBookingResponse>> cancelPaidBooking(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody CancelBookingRequest request) {
        CancelBookingResponse response =
                cancellationService.cancelPaidBooking(principal.getId(), id, request, idempotencyKey);
        HttpStatus status = response.bookingStatus() == BookingStatus.REFUND_REQUIRED
                ? HttpStatus.ACCEPTED
                : HttpStatus.OK;
        return ResponseEntity.status(status).body(ApiResponse.of(response));
    }
}
