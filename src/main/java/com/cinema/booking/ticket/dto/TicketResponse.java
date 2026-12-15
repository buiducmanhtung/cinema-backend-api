package com.cinema.booking.ticket.dto;

import com.cinema.booking.catalog.enums.SeatType;
import com.cinema.booking.ticket.enums.TicketStatus;
import java.time.Instant;

public record TicketResponse(
        Long id,
        String ticketCode,
        String qrPayload,
        TicketStatus status,
        Long bookingId,
        String bookingCode,
        Long showtimeId,
        String movieTitle,
        String cinemaName,
        String screenName,
        Instant startTime,
        String seatCode,
        SeatType seatType,
        Instant checkedInAt
) {
}
