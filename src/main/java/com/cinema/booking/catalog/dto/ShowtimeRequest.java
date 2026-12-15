package com.cinema.booking.catalog.dto;

import com.cinema.booking.catalog.enums.LanguageType;
import com.cinema.booking.catalog.enums.ShowtimeFormat;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public record ShowtimeRequest(
        @NotNull Long movieId,
        @NotNull Long screenId,
        @NotNull Instant startTime,
        @NotNull @Min(1000) Long basePrice,
        @NotNull ShowtimeFormat format,
        @NotNull LanguageType languageType
) {
}
