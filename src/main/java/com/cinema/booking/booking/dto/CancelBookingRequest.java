package com.cinema.booking.booking.dto;

import jakarta.validation.constraints.NotBlank;

public record CancelBookingRequest(
        @NotBlank(message = "Lý do hủy đơn không được để trống")
        String reason
) {
}
