package com.cinema.booking.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
        @NotBlank(message = "Họ tên không được để trống")
        @Size(max = 150)
        String fullName,

        @Size(max = 20)
        String phone
) {
}
