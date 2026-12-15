package com.cinema.booking.promotion.controller;

import com.cinema.booking.common.dto.ApiResponse;
import com.cinema.booking.common.util.PaginationUtil;
import com.cinema.booking.promotion.dto.PromotionRequest;
import com.cinema.booking.promotion.dto.PromotionResponse;
import com.cinema.booking.promotion.service.PromotionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/promotions")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Tag(name = "Admin - Promotions", description = "Quản lý mã khuyến mãi")
public class AdminPromotionController {

    private final PromotionService promotionService;

    @GetMapping
    @Operation(summary = "Danh sách mã khuyến mãi phân trang")
    public ResponseEntity<ApiResponse<List<PromotionResponse>>> listPromotions(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer limit) {
        Page<PromotionResponse> result = promotionService.listPromotions(
                PaginationUtil.toPageable(page, limit, Sort.by(Sort.Direction.DESC, "createdAt")));
        return ResponseEntity.ok(ApiResponse.of(result.getContent(), PaginationUtil.toMeta(result)));
    }

    @PostMapping
    @Operation(summary = "Tạo mã khuyến mãi mới")
    public ResponseEntity<ApiResponse<PromotionResponse>> createPromotion(
            @Valid @RequestBody PromotionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.of(promotionService.createPromotion(request)));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Cập nhật mã khuyến mãi")
    public ResponseEntity<ApiResponse<PromotionResponse>> updatePromotion(
            @PathVariable Long id,
            @Valid @RequestBody PromotionRequest request) {
        return ResponseEntity.ok(ApiResponse.of(promotionService.updatePromotion(id, request)));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Xóa mã khuyến mãi (chỉ khi chưa có lượt sử dụng)")
    public ResponseEntity<Void> deletePromotion(@PathVariable Long id) {
        promotionService.deleteOrDeactivate(id);
        return ResponseEntity.noContent().build();
    }
}
