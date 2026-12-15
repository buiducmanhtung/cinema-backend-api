package com.cinema.booking.ticket.dto;

import java.time.Instant;

public record CheckInResponse(
        String ticketCode,
        String movieTitle,
        String cinemaName,
        String screenName,
        String seatCode,
        Instant startTime,
        Instant checkedInAt
) {
}
