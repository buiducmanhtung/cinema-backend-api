package com.cinema.booking.booking.dto;

import jakarta.validation.constraints.NotBlank;

public record CreateBookingRequest(
        @NotBlank(message = "holdId không được để trống")
        String holdId,

        String promotionCode
) {
}
