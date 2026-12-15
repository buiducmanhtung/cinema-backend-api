package com.cinema.booking.ticket.repository;

import com.cinema.booking.ticket.entity.Ticket;
import com.cinema.booking.ticket.enums.TicketStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TicketRepository extends JpaRepository<Ticket, Long> {

    Optional<Ticket> findByTicketCode(String ticketCode);

    Optional<Ticket> findByTicketCodeAndBookingUserId(String ticketCode, Long userId);

    List<Ticket> findByBookingId(Long bookingId);

    boolean existsByBookingIdAndStatus(Long bookingId, TicketStatus status);

    @Query("""
            SELECT t FROM Ticket t
            JOIN FETCH t.showtime s
            JOIN FETCH s.movie
            JOIN FETCH t.seat
            WHERE t.booking.user.id = :userId
            ORDER BY s.startTime ASC
            """)
    Page<Ticket> findByUserIdOrderByShowtimeAsc(@Param("userId") Long userId, Pageable pageable);

    @Modifying
    @Query("""
            UPDATE Ticket t
            SET t.status = com.cinema.booking.ticket.enums.TicketStatus.USED,
                t.checkedInAt = :checkedInAt,
                t.checkedInBy.id = :staffId,
                t.version = t.version + 1
            WHERE t.id = :ticketId
              AND t.status = com.cinema.booking.ticket.enums.TicketStatus.VALID
            """)
    int markAsUsedConditionally(
            @Param("ticketId") Long ticketId,
            @Param("checkedInAt") Instant checkedInAt,
            @Param("staffId") Long staffId);

    @Modifying
    @Query("""
            UPDATE Ticket t
            SET t.status = com.cinema.booking.ticket.enums.TicketStatus.VOID,
                t.version = t.version + 1
            WHERE t.booking.id = :bookingId
              AND t.status = com.cinema.booking.ticket.enums.TicketStatus.VALID
            """)
    int voidValidTicketsByBookingId(@Param("bookingId") Long bookingId);
}
