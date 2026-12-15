package com.cinema.booking.booking.dto;

import java.time.Instant;
import java.util.List;

public record HoldResponse(
        String holdId,
        Long showtimeId,
        List<Long> seatIds,
        Instant expiresAt,
        Instant serverTime
) {
}
