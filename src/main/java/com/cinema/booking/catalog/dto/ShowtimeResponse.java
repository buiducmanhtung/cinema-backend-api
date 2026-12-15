package com.cinema.booking.catalog.dto;

import com.cinema.booking.catalog.enums.LanguageType;
import com.cinema.booking.catalog.enums.ShowtimeFormat;
import com.cinema.booking.catalog.enums.ShowtimeStatus;
import java.time.Instant;

public record ShowtimeResponse(
        Long id,
        Long movieId,
        String movieTitle,
        Long cinemaId,
        String cinemaName,
        Long screenId,
        String screenName,
        Instant startTime,
        Instant endTime,
        Long basePrice,
        ShowtimeFormat format,
        LanguageType languageType,
        ShowtimeStatus status,
        Long availableSeats
) {
}
