package com.cinema.booking.catalog.dto;

public record ScreenResponse(
        Long id,
        Long cinemaId,
        String name,
        Integer rowsCount,
        Integer colsCount,
        Integer totalSeats,
        boolean active
) {
}
