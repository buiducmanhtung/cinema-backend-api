package com.cinema.booking.promotion.mapper;

import com.cinema.booking.promotion.dto.PromotionResponse;
import com.cinema.booking.promotion.entity.Promotion;
import org.springframework.stereotype.Component;

@Component
public class PromotionMapper {

    public PromotionResponse toResponse(Promotion promotion) {
        return new PromotionResponse(
                promotion.getId(),
                promotion.getCode(),
                promotion.getDescription(),
                promotion.getType(),
                promotion.getValue(),
                promotion.getMaxDiscount(),
                promotion.getMinOrderAmount(),
                promotion.getUsageLimit(),
                promotion.getUsedCount(),
                promotion.getStartAt(),
                promotion.getEndAt(),
                promotion.isActive());
    }
}
