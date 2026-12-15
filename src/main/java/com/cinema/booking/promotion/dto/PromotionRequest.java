package com.cinema.booking.promotion.dto;

import com.cinema.booking.promotion.enums.PromotionType;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public record PromotionRequest(
        @NotBlank @Size(max = 50) String code,
        @Size(max = 255) String description,
        @NotNull PromotionType type,
        @NotNull @Min(1) Long value,
        @Min(1) Long maxDiscount,
        @Min(0) Long minOrderAmount,
        @NotNull @Min(1) Integer usageLimit,
        @NotNull Instant startAt,
        @NotNull Instant endAt,
        Boolean active
) {
}
