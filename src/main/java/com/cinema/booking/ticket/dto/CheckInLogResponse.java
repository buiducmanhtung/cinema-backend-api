package com.cinema.booking.ticket.dto;

import com.cinema.booking.ticket.enums.CheckInResult;
import java.time.Instant;

public record CheckInLogResponse(
        Long id,
        Long ticketId,
        String ticketCode,
        Long staffId,
        String staffEmail,
        CheckInResult result,
        String reason,
        Instant createdAt
) {
}
