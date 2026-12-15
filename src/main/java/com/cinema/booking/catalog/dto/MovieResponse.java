package com.cinema.booking.catalog.dto;

import com.cinema.booking.catalog.enums.AgeRating;
import com.cinema.booking.catalog.enums.MovieStatus;
import java.time.Instant;
import java.time.LocalDate;

public record MovieResponse(
        Long id,
        String title,
        String description,
        Integer durationMinutes,
        String genre,
        LocalDate releaseDate,
        AgeRating ageRating,
        MovieStatus status,
        String posterUrl,
        String trailerUrl,
        Instant createdAt
) {
}
