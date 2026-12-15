package com.cinema.booking.catalog.dto;

import java.time.Instant;
import java.util.List;

public record SeatMapResponse(
        Long showtimeId,
        Long screenId,
        String screenName,
        Integer rowsCount,
        Integer colsCount,
        Long basePrice,
        Instant startTime,
        List<SeatItemResponse> seats
) {
}
