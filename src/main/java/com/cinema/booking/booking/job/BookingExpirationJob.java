package com.cinema.booking.booking.job;

import com.cinema.booking.booking.entity.Booking;
import com.cinema.booking.booking.enums.BookingStatus;
import com.cinema.booking.booking.repository.BookingRepository;
import com.cinema.booking.booking.repository.BookingSeatRepository;
import com.cinema.booking.promotion.service.PromotionService;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
public class BookingExpirationJob {

    private final BookingRepository bookingRepository;
    private final BookingSeatRepository bookingSeatRepository;
    private final PromotionService promotionService;
    private final Clock clock;

    /**
     * US-20: Automatically expire PENDING bookings past expires_at every minute.
     */
    @Scheduled(fixedDelayString = "60000")
    public void expireOverdueBookings() {
        Instant now = Instant.now(clock);
        List<Booking> overdue = bookingRepository.findByStatusAndExpiresAtBefore(BookingStatus.PENDING, now);
        for (Booking booking : overdue) {
            try {
                expireSingleBooking(booking.getId(), now);
            } catch (OptimisticLockingFailureException ex) {
                log.info("Skipped expiring booking {} due to concurrent update (likely webhook)", booking.getId());
            } catch (Exception ex) {
                log.error("Failed to expire booking {}", booking.getId(), ex);
            }
        }
    }

    @Transactional
    public void expireSingleBooking(Long bookingId, Instant now) {
        Booking booking = bookingRepository.findById(bookingId).orElse(null);
        if (booking == null
                || booking.getStatus() != BookingStatus.PENDING
                || booking.getExpiresAt().isAfter(now)) {
            return;
        }
        booking.setStatus(BookingStatus.EXPIRED);
        bookingRepository.save(booking);
        bookingSeatRepository.deactivateByBookingId(bookingId);
        promotionService.releaseUsageForBooking(bookingId);
    }
}
