package com.cinema.booking.catalog.dto;

import com.cinema.booking.catalog.enums.BulkMode;
import com.cinema.booking.catalog.enums.LanguageType;
import com.cinema.booking.catalog.enums.ShowtimeFormat;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public record BulkShowtimeRequest(
        @NotNull Long movieId,
        @NotNull Long screenId,
        @NotNull @Min(1000) Long basePrice,
        @NotNull ShowtimeFormat format,
        @NotNull LanguageType languageType,
        @NotEmpty @Size(max = 50, message = "Tối đa 50 suất chiếu mỗi lần tạo hàng loạt") List<Instant> startTimes,
        BulkMode mode
) {
}
