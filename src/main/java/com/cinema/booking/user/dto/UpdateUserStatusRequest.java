package com.cinema.booking.user.dto;

import com.cinema.booking.user.enums.UserStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateUserStatusRequest(
        @NotNull(message = "Trạng thái không được để trống")
        UserStatus status,

        String reason
) {
}
