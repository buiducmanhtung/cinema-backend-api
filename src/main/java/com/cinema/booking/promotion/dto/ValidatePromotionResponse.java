package com.cinema.booking.promotion.dto;

public record ValidatePromotionResponse(
        String code,
        long subtotalAmount,
        long discountAmount,
        long finalAmount
) {
}
