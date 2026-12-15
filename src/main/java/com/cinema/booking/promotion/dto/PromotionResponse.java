package com.cinema.booking.promotion.dto;

import com.cinema.booking.promotion.enums.PromotionType;
import java.time.Instant;

public record PromotionResponse(
        Long id,
        String code,
        String description,
        PromotionType type,
        Long value,
        Long maxDiscount,
        Long minOrderAmount,
        Integer usageLimit,
        Integer usedCount,
        Instant startAt,
        Instant endAt,
        boolean active
) {
}
