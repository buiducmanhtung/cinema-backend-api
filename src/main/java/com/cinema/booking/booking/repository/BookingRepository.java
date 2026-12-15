package com.cinema.booking.booking.repository;

import com.cinema.booking.booking.entity.Booking;
import com.cinema.booking.booking.enums.BookingStatus;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    Optional<Booking> findByIdAndUserId(Long id, Long userId);

    Optional<Booking> findByBookingCode(String bookingCode);

    long countByUserIdAndStatus(Long userId, BookingStatus status);

    boolean existsByShowtimeIdAndStatusIn(Long showtimeId, Collection<BookingStatus> statuses);

    List<Booking> findByShowtimeIdAndStatusIn(Long showtimeId, Collection<BookingStatus> statuses);

    List<Booking> findByStatusAndExpiresAtBefore(BookingStatus status, Instant now);

    Page<Booking> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    Page<Booking> findByUserIdAndStatusOrderByCreatedAtDesc(Long userId, BookingStatus status, Pageable pageable);

    Page<Booking> findByStatusOrderByCreatedAtDesc(BookingStatus status, Pageable pageable);

    @Query("""
            SELECT b FROM Booking b
            JOIN FETCH b.showtime s
            JOIN FETCH s.screen sc
            JOIN FETCH b.user u
            WHERE (:cinemaId IS NULL OR sc.cinema.id = :cinemaId)
              AND (:bookingCode IS NULL OR b.bookingCode = :bookingCode)
              AND (:email IS NULL OR LOWER(u.email) = LOWER(:email))
              AND (:phone IS NULL OR u.phone = :phone)
            ORDER BY b.createdAt DESC
            """)
    Page<Booking> searchForStaff(
            @Param("cinemaId") Long cinemaId,
            @Param("bookingCode") String bookingCode,
            @Param("email") String email,
            @Param("phone") String phone,
            Pageable pageable);

    @Query("""
            SELECT b FROM Booking b
            WHERE b.status = com.cinema.booking.booking.enums.BookingStatus.PAID
              AND b.paidAt >= :fromTime
              AND b.paidAt < :toTime
            """)
    List<Booking> findPaidBookingsInPeriod(
            @Param("fromTime") Instant fromTime,
            @Param("toTime") Instant toTime);
}
