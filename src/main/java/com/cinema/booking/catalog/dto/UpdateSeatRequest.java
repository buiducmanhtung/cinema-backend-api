package com.cinema.booking.catalog.dto;

import com.cinema.booking.catalog.enums.SeatType;

public record UpdateSeatRequest(
        SeatType seatType,
        Boolean active
) {
}
