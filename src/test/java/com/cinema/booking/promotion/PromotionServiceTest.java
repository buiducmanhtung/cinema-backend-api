package com.cinema.booking.promotion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.cinema.booking.common.exception.BusinessException;
import com.cinema.booking.common.exception.ErrorCode;
import com.cinema.booking.promotion.dto.ValidatePromotionRequest;
import com.cinema.booking.promotion.dto.ValidatePromotionResponse;
import com.cinema.booking.promotion.entity.Promotion;
import com.cinema.booking.promotion.enums.PromotionType;
import com.cinema.booking.promotion.mapper.PromotionMapper;
import com.cinema.booking.promotion.repository.PromotionRepository;
import com.cinema.booking.promotion.repository.PromotionUsageRepository;
import com.cinema.booking.promotion.service.PromotionService;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PromotionServiceTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-06-15T10:00:00Z");

    @Mock
    private PromotionRepository promotionRepository;

    @Mock
    private PromotionUsageRepository promotionUsageRepository;

    @Mock
    private PromotionMapper promotionMapper;

    private PromotionService promotionService;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
        promotionService = new PromotionService(
                promotionRepository, promotionUsageRepository, promotionMapper, fixedClock);
    }

    @Test
    void calculateDiscountShouldApplyPercentWithMaxDiscountCap() {
        Promotion promo = Promotion.builder()
                .type(PromotionType.PERCENT)
                .value(20L)
                .maxDiscount(50_000L)
                .build();

        // 20% of 200,000 = 40,000 (below maxDiscount 50,000)
        assertThat(promotionService.calculateDiscount(promo, 200_000L)).isEqualTo(40_000L);

        // 20% of 400,000 = 80,000 -> capped at maxDiscount 50,000
        assertThat(promotionService.calculateDiscount(promo, 400_000L)).isEqualTo(50_000L);
    }

    @Test
    void calculateDiscountShouldCapPercentAndFixedAt50PercentOfSubtotal() {
        Promotion percent80 = Promotion.builder()
                .type(PromotionType.PERCENT)
                .value(80L)
                .maxDiscount(500_000L)
                .build();
        // 80% of 200,000 = 160,000 -> capped at 50% of subtotal = 100,000
        assertThat(promotionService.calculateDiscount(percent80, 200_000L)).isEqualTo(100_000L);

        Promotion fixedLarge = Promotion.builder()
                .type(PromotionType.FIXED)
                .value(80_000L)
                .build();
        // Fixed 80,000 on 100,000 subtotal -> capped at 50% = 50,000
        assertThat(promotionService.calculateDiscount(fixedLarge, 100_000L)).isEqualTo(50_000L);
    }

    @Test
    void validateForPreviewShouldReturnDiscountWhenPromotionIsValid() {
        Promotion promo = activePromotion("WELCOME20", PromotionType.PERCENT, 20L, 50_000L, 100_000L, 100, 10);
        when(promotionRepository.findByCodeIgnoreCase("WELCOME20")).thenReturn(Optional.of(promo));
        when(promotionUsageRepository.existsByPromotionIdAndUserIdAndReleasedAtIsNull(1L, 42L))
                .thenReturn(false);

        ValidatePromotionResponse response =
                promotionService.validateForPreview(42L, new ValidatePromotionRequest("WELCOME20", 200_000L));

        assertThat(response.code()).isEqualTo("WELCOME20");
        assertThat(response.subtotalAmount()).isEqualTo(200_000L);
        assertThat(response.discountAmount()).isEqualTo(40_000L);
        assertThat(response.finalAmount()).isEqualTo(160_000L);
    }

    @Test
    void validateForPreviewShouldThrowWhenExpired() {
        Promotion expired = activePromotion("EXPIRED", PromotionType.FIXED, 20_000L, null, 0L, 100, 0);
        expired.setStartAt(FIXED_NOW.minus(10, ChronoUnit.DAYS));
        expired.setEndAt(FIXED_NOW.minus(1, ChronoUnit.HOURS));
        when(promotionRepository.findByCodeIgnoreCase("EXPIRED")).thenReturn(Optional.of(expired));

        assertThatThrownBy(() ->
                        promotionService.validateForPreview(42L, new ValidatePromotionRequest("EXPIRED", 200_000L)))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(ErrorCode.PROMO_INVALID);
    }

    @Test
    void validateForPreviewShouldThrowWhenInactive() {
        Promotion inactive = activePromotion("INACTIVE", PromotionType.FIXED, 20_000L, null, 0L, 100, 0);
        inactive.setActive(false);
        when(promotionRepository.findByCodeIgnoreCase("INACTIVE")).thenReturn(Optional.of(inactive));

        assertThatThrownBy(() ->
                        promotionService.validateForPreview(42L, new ValidatePromotionRequest("INACTIVE", 200_000L)))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(ErrorCode.PROMO_INVALID);
    }

    @Test
    void validateForPreviewShouldThrowWhenUsageLimitReached() {
        Promotion maxed = activePromotion("MAXED", PromotionType.FIXED, 20_000L, null, 0L, 100, 100);
        when(promotionRepository.findByCodeIgnoreCase("MAXED")).thenReturn(Optional.of(maxed));

        assertThatThrownBy(() ->
                        promotionService.validateForPreview(42L, new ValidatePromotionRequest("MAXED", 200_000L)))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(ErrorCode.PROMO_INVALID);
    }

    @Test
    void validateForPreviewShouldThrowWhenUserAlreadyUsedPromotion() {
        Promotion promo = activePromotion("WELCOME20", PromotionType.PERCENT, 20L, 50_000L, 0L, 100, 5);
        when(promotionRepository.findByCodeIgnoreCase("WELCOME20")).thenReturn(Optional.of(promo));
        when(promotionUsageRepository.existsByPromotionIdAndUserIdAndReleasedAtIsNull(1L, 42L))
                .thenReturn(true);

        assertThatThrownBy(() ->
                        promotionService.validateForPreview(42L, new ValidatePromotionRequest("WELCOME20", 200_000L)))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(ErrorCode.PROMO_INVALID);
    }

    @Test
    void validateForPreviewShouldThrowWhenSubtotalBelowMinOrderAmount() {
        Promotion promo = activePromotion("GIAM30K", PromotionType.FIXED, 30_000L, null, 100_000L, 100, 0);
        when(promotionRepository.findByCodeIgnoreCase("GIAM30K")).thenReturn(Optional.of(promo));

        assertThatThrownBy(() ->
                        promotionService.validateForPreview(42L, new ValidatePromotionRequest("GIAM30K", 85_000L)))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(ErrorCode.PROMO_INVALID);
    }

    private Promotion activePromotion(
            String code,
            PromotionType type,
            long value,
            Long maxDiscount,
            long minOrderAmount,
            int usageLimit,
            int usedCount) {
        return Promotion.builder()
                .id(1L)
                .code(code)
                .type(type)
                .value(value)
                .maxDiscount(maxDiscount)
                .minOrderAmount(minOrderAmount)
                .usageLimit(usageLimit)
                .usedCount(usedCount)
                .startAt(FIXED_NOW.minus(1, ChronoUnit.DAYS))
                .endAt(FIXED_NOW.plus(30, ChronoUnit.DAYS))
                .active(true)
                .build();
    }
}
