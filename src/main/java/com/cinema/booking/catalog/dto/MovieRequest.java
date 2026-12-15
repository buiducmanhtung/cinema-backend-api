package com.cinema.booking.catalog.dto;

import com.cinema.booking.catalog.enums.AgeRating;
import com.cinema.booking.catalog.enums.MovieStatus;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record MovieRequest(
        @NotBlank @Size(max = 255) String title,
        String description,
        @NotNull @Min(1) Integer durationMinutes,
        @NotBlank @Size(max = 100) String genre,
        LocalDate releaseDate,
        @NotNull AgeRating ageRating,
        @NotNull MovieStatus status,
        @Size(max = 500) String posterUrl,
        @Size(max = 500) String trailerUrl
) {
}
