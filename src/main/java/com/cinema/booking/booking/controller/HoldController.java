package com.cinema.booking.booking.controller;

import com.cinema.booking.auth.security.UserPrincipal;
import com.cinema.booking.booking.dto.CreateHoldRequest;
import com.cinema.booking.booking.dto.HoldResponse;
import com.cinema.booking.booking.service.HoldService;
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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/showtimes/{id}/holds")
@PreAuthorize("hasRole('CUSTOMER')")
@RequiredArgsConstructor
@Tag(name = "Booking - Holds", description = "Giữ ghế tạm thời (TTL 10 phút) và nhả ghế")
public class HoldController {

    private final HoldService holdService;

    @PostMapping
    @Operation(summary = "Giữ danh sách ghế cho suất chiếu (All-or-Nothing)")
    public ResponseEntity<ApiResponse<HoldResponse>> createHold(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody CreateHoldRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.of(holdService.createHold(principal.getId(), id, request)));
    }

    @DeleteMapping("/{holdId}")
    @Operation(summary = "Nhả phiên giữ ghế đang hoạt động")
    public ResponseEntity<Void> releaseHold(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @PathVariable String holdId) {
        holdService.releaseHold(principal.getId(), id, holdId);
        return ResponseEntity.noContent().build();
    }
}
