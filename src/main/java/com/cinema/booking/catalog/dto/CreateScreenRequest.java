package com.cinema.booking.catalog.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record CreateScreenRequest(
        @NotNull Long cinemaId,
        @NotBlank @Size(max = 100) String name,
        @NotNull @Min(1) @Max(26) Integer rowsCount,
        @NotNull @Min(1) @Max(40) Integer colsCount,
        List<String> vipRows,
        List<String> coupleRows
) {
}
