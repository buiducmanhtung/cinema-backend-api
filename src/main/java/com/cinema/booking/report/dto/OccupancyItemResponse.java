package com.cinema.booking.report.dto;

import java.time.Instant;

public record OccupancyItemResponse(
        Long showtimeId,
        Long movieId,
        String movieTitle,
        Long cinemaId,
        String cinemaName,
        String screenName,
        Instant startTime,
        long soldSeats,
        long availableCapacity,
        double occupancyRate
) {
}
