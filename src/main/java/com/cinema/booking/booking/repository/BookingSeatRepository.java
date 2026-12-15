package com.cinema.booking.booking.repository;

import com.cinema.booking.booking.entity.BookingSeat;
import com.cinema.booking.booking.enums.BookingStatus;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookingSeatRepository extends JpaRepository<BookingSeat, Long> {

    List<BookingSeat> findByBookingId(Long bookingId);

    List<BookingSeat> findByShowtimeIdAndActiveTrue(Long showtimeId);

    long countByShowtimeIdAndActiveTrue(Long showtimeId);

    @Query("""
            SELECT COUNT(bs) FROM BookingSeat bs
            WHERE bs.showtime.id = :showtimeId
              AND bs.active = TRUE
              AND bs.booking.status = :status
            """)
    long countByShowtimeIdAndBookingStatus(
            @Param("showtimeId") Long showtimeId,
            @Param("status") BookingStatus status);

    @Query("""
            SELECT CASE WHEN COUNT(bs) > 0 THEN TRUE ELSE FALSE END
            FROM BookingSeat bs
            WHERE bs.seat.id = :seatId
              AND bs.active = TRUE
              AND bs.showtime.startTime > :now
              AND bs.booking.status IN :statuses
            """)
    boolean existsActiveFutureBookingForSeat(
            @Param("seatId") Long seatId,
            @Param("now") Instant now,
            @Param("statuses") Collection<BookingStatus> statuses);

    @Modifying
    @Query("UPDATE BookingSeat bs SET bs.active = FALSE WHERE bs.booking.id = :bookingId AND bs.active = TRUE")
    int deactivateByBookingId(@Param("bookingId") Long bookingId);
}
