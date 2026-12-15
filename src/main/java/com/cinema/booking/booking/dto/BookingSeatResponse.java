package com.cinema.booking.booking.dto;

import com.cinema.booking.catalog.enums.SeatType;

public record BookingSeatResponse(
        Long seatId,
        String seatCode,
        SeatType seatType,
        long unitPrice
) {
}
