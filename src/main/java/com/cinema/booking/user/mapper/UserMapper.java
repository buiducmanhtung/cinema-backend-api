package com.cinema.booking.user.mapper;

import com.cinema.booking.user.dto.UserProfileResponse;
import com.cinema.booking.user.entity.User;
import org.springframework.stereotype.Component;

@Component
public class UserMapper {

    public UserProfileResponse toProfileResponse(User user) {
        return new UserProfileResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getPhone(),
                user.getRole(),
                user.getStatus(),
                user.getCinema() != null ? user.getCinema().getId() : null,
                user.getCinema() != null ? user.getCinema().getName() : null,
                user.getConsentAt(),
                user.getCreatedAt());
    }
}
