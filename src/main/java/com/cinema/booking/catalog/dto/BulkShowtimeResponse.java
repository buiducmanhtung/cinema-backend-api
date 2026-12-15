package com.cinema.booking.catalog.dto;

import java.time.Instant;
import java.util.List;

public record BulkShowtimeResponse(
        List<ShowtimeResponse> created,
        List<SkippedSlot> skipped
) {
    public record SkippedSlot(Instant startTime, String reason) {
    }
}
