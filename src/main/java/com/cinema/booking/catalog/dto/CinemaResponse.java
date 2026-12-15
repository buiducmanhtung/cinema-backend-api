package com.cinema.booking.catalog.dto;

import java.util.List;

public record CinemaResponse(
        Long id,
        String name,
        String address,
        String city,
        String phone,
        boolean active,
        List<ScreenResponse> screens
) {
}
