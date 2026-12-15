package com.cinema.booking.promotion.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record ValidatePromotionRequest(
        @NotBlank String code,
        @NotNull @Min(1) Long subtotalAmount
) {
}
