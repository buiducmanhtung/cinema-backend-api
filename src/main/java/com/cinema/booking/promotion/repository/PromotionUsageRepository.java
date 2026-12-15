package com.cinema.booking.promotion.repository;

import com.cinema.booking.promotion.entity.PromotionUsage;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PromotionUsageRepository extends JpaRepository<PromotionUsage, Long> {

    boolean existsByPromotionIdAndUserIdAndReleasedAtIsNull(Long promotionId, Long userId);

    boolean existsByPromotionId(Long promotionId);

    Optional<PromotionUsage> findByBookingIdAndReleasedAtIsNull(Long bookingId);
}
