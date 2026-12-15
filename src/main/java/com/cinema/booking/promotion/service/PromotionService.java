package com.cinema.booking.promotion.service;

import com.cinema.booking.booking.entity.Booking;
import com.cinema.booking.common.exception.BusinessException;
import com.cinema.booking.common.exception.ErrorCode;
import com.cinema.booking.promotion.dto.PromotionRequest;
import com.cinema.booking.promotion.dto.PromotionResponse;
import com.cinema.booking.promotion.dto.ValidatePromotionRequest;
import com.cinema.booking.promotion.dto.ValidatePromotionResponse;
import com.cinema.booking.promotion.entity.Promotion;
import com.cinema.booking.promotion.entity.PromotionUsage;
import com.cinema.booking.promotion.enums.PromotionType;
import com.cinema.booking.promotion.mapper.PromotionMapper;
import com.cinema.booking.promotion.repository.PromotionRepository;
import com.cinema.booking.promotion.repository.PromotionUsageRepository;
import com.cinema.booking.user.entity.User;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PromotionService {

    private final PromotionRepository promotionRepository;
    private final PromotionUsageRepository promotionUsageRepository;
    private final PromotionMapper promotionMapper;
    private final Clock clock;

    @Transactional(readOnly = true)
    public Page<PromotionResponse> listPromotions(Pageable pageable) {
        return promotionRepository.findAll(pageable).map(promotionMapper::toResponse);
    }

    @Transactional
    public PromotionResponse createPromotion(PromotionRequest request) {
        validateRequest(request);
        String normalizedCode = request.code().trim().toUpperCase();
        if (promotionRepository.existsByCodeIgnoreCase(normalizedCode)) {
            throw new BusinessException(ErrorCode.CONFLICT, "Mã khuyến mãi đã tồn tại");
        }

        Promotion promotion = Promotion.builder()
                .code(normalizedCode)
                .description(request.description())
                .type(request.type())
                .value(request.value())
                .maxDiscount(request.maxDiscount())
                .minOrderAmount(request.minOrderAmount() != null ? request.minOrderAmount() : 0L)
                .usageLimit(request.usageLimit())
                .usedCount(0)
                .startAt(request.startAt())
                .endAt(request.endAt())
                .active(request.active() == null || request.active())
                .build();
        return promotionMapper.toResponse(promotionRepository.save(promotion));
    }

    @Transactional
    public PromotionResponse updatePromotion(Long id, PromotionRequest request) {
        validateRequest(request);
        Promotion promotion = promotionRepository
                .findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Không tìm thấy mã khuyến mãi"));

        promotion.setDescription(request.description());
        promotion.setType(request.type());
        promotion.setValue(request.value());
        promotion.setMaxDiscount(request.maxDiscount());
        promotion.setMinOrderAmount(request.minOrderAmount() != null ? request.minOrderAmount() : 0L);
        promotion.setUsageLimit(request.usageLimit());
        promotion.setStartAt(request.startAt());
        promotion.setEndAt(request.endAt());
        if (request.active() != null) {
            promotion.setActive(request.active());
        }
        return promotionMapper.toResponse(promotionRepository.save(promotion));
    }

    @Transactional
    public void deleteOrDeactivate(Long id) {
        Promotion promotion = promotionRepository
                .findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Không tìm thấy mã khuyến mãi"));

        if (promotionUsageRepository.existsByPromotionId(id)) {
            throw new BusinessException(
                    ErrorCode.CONFLICT, "Mã khuyến mãi đã có lượt sử dụng, chỉ được vô hiệu hóa thay vì xóa");
        }
        promotionRepository.delete(promotion);
    }

    @Transactional(readOnly = true)
    public ValidatePromotionResponse validateForPreview(Long userId, ValidatePromotionRequest request) {
        Promotion promo = findAndCheckEligibility(request.code(), userId, request.subtotalAmount());
        long discount = calculateDiscount(promo, request.subtotalAmount());
        return new ValidatePromotionResponse(
                promo.getCode(), request.subtotalAmount(), discount, request.subtotalAmount() - discount);
    }

    @Transactional
    public AppliedPromotion reservePromotionForBooking(String code, User user, long subtotalAmount) {
        Promotion promo = findAndCheckEligibility(code, user.getId(), subtotalAmount);
        int updated = promotionRepository.incrementUsedCountAtomically(promo.getId());
        if (updated == 0) {
            throw promoInvalid("Mã khuyến mãi đã hết lượt sử dụng");
        }
        long discount = calculateDiscount(promo, subtotalAmount);
        return new AppliedPromotion(promo, discount);
    }

    @Transactional
    public void recordUsage(Promotion promotion, User user, Booking booking) {
        PromotionUsage usage = PromotionUsage.builder()
                .promotion(promotion)
                .user(user)
                .booking(booking)
                .build();
        promotionUsageRepository.save(usage);
    }

    @Transactional
    public void releaseUsageForBooking(Long bookingId) {
        promotionUsageRepository.findByBookingIdAndReleasedAtIsNull(bookingId).ifPresent(usage -> {
            usage.setReleasedAt(Instant.now(clock));
            promotionUsageRepository.save(usage);
            promotionRepository.decrementUsedCountAtomically(usage.getPromotion().getId());
        });
    }

    private Promotion findAndCheckEligibility(String rawCode, Long userId, long subtotalAmount) {
        Instant now = Instant.now(clock);
        Promotion promo = promotionRepository
                .findByCodeIgnoreCase(rawCode.trim())
                .orElseThrow(() -> promoInvalid("Mã khuyến mãi không tồn tại"));

        if (!promo.isActive()) {
            throw promoInvalid("Mã khuyến mãi đã bị vô hiệu hóa");
        }
        if (now.isBefore(promo.getStartAt()) || now.isAfter(promo.getEndAt())) {
            throw promoInvalid("Mã khuyến mãi chưa đến hoặc đã hết thời gian áp dụng");
        }
        if (promo.getUsedCount() >= promo.getUsageLimit()) {
            throw promoInvalid("Mã khuyến mãi đã hết lượt sử dụng");
        }
        if (subtotalAmount < promo.getMinOrderAmount()) {
            throw promoInvalid("Đơn hàng chưa đạt giá trị tối thiểu để áp mã");
        }
        if (promotionUsageRepository.existsByPromotionIdAndUserIdAndReleasedAtIsNull(promo.getId(), userId)) {
            throw promoInvalid("Bạn đã sử dụng mã khuyến mãi này");
        }
        return promo;
    }

    /**
     * BR-PRM-02: Discount cannot exceed 50% of subtotal so total is always > 0.
     */
    public long calculateDiscount(Promotion promo, long subtotalAmount) {
        long rawDiscount;
        if (promo.getType() == PromotionType.PERCENT) {
            rawDiscount = (subtotalAmount * promo.getValue()) / 100;
            if (promo.getMaxDiscount() != null) {
                rawDiscount = Math.min(rawDiscount, promo.getMaxDiscount());
            }
        } else {
            rawDiscount = promo.getValue();
        }
        long maxAllowed = subtotalAmount / 2;
        return Math.min(rawDiscount, maxAllowed);
    }

    private void validateRequest(PromotionRequest request) {
        if (!request.endAt().isAfter(request.startAt())) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Thời gian kết thúc phải sau thời gian bắt đầu");
        }
        if (request.type() == PromotionType.PERCENT && request.value() > 100) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Phần trăm giảm giá không được vượt quá 100");
        }
    }

    private BusinessException promoInvalid(String reason) {
        return new BusinessException(ErrorCode.PROMO_INVALID, reason, Map.of("reason", reason));
    }

    public record AppliedPromotion(Promotion promotion, long discountAmount) {
    }
}
