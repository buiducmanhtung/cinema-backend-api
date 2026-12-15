package com.cinema.booking.catalog.dto;

import com.cinema.booking.catalog.enums.SeatType;

public record SeatItemResponse(
        Long id,
        String rowLabel,
        Integer colNumber,
        String seatCode,
        SeatType seatType,
        Long price,
        String status,
        boolean heldByMe
) {
}
