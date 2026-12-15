package com.cinema.booking.user.dto;

import com.cinema.booking.user.enums.UserRole;
import com.cinema.booking.user.enums.UserStatus;
import java.time.Instant;

public record UserProfileResponse(
        Long id,
        String email,
        String fullName,
        String phone,
        UserRole role,
        UserStatus status,
        Long cinemaId,
        String cinemaName,
        Instant consentAt,
        Instant createdAt
) {
}
