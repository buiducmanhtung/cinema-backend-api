package com.cinema.booking.booking.dto;

import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public record CreateHoldRequest(
        @NotEmpty(message = "Danh sách ghế không được để trống")
        List<Long> seatIds
) {
}
