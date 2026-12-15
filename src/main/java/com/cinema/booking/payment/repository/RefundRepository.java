package com.cinema.booking.payment.repository;

import com.cinema.booking.payment.entity.Refund;
import com.cinema.booking.payment.enums.RefundInitiator;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RefundRepository extends JpaRepository<Refund, Long> {

    List<Refund> findByBookingIdOrderByCreatedAtDesc(Long bookingId);

    Page<Refund> findAllByOrderByCreatedAtDesc(Pageable pageable);

    long countByInitiatedByUserIdAndInitiatedByAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
            Long userId, RefundInitiator initiatedBy, Instant monthStart, Instant monthEnd);
}
