package com.cinema.booking.promotion.controller;

import com.cinema.booking.auth.security.UserPrincipal;
import com.cinema.booking.common.dto.ApiResponse;
import com.cinema.booking.promotion.dto.ValidatePromotionRequest;
import com.cinema.booking.promotion.dto.ValidatePromotionResponse;
import com.cinema.booking.promotion.service.PromotionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/promotions")
@PreAuthorize("hasRole('CUSTOMER')")
@RequiredArgsConstructor
@Tag(name = "Promotions", description = "Kiểm tra và xem trước giảm giá từ mã khuyến mãi")
public class PromotionController {

    private final PromotionService promotionService;

    @PostMapping("/validate")
    @Operation(summary = "Kiểm tra tính hợp lệ và số tiền được giảm của mã khuyến mãi")
    public ResponseEntity<ApiResponse<ValidatePromotionResponse>> validatePromotion(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody ValidatePromotionRequest request) {
        return ResponseEntity.ok(ApiResponse.of(
                promotionService.validateForPreview(principal.getId(), request)));
    }
}
