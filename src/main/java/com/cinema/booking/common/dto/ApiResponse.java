package com.cinema.booking.common.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import org.slf4j.MDC;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiResponse<T>(
        T data,
        PageMeta meta,
        Instant serverTime,
        String correlationId
) {
    public static <T> ApiResponse<T> of(T data) {
        return new ApiResponse<>(data, null, Instant.now(), MDC.get("correlationId"));
    }

    public static <T> ApiResponse<T> of(T data, PageMeta meta) {
        return new ApiResponse<>(data, meta, Instant.now(), MDC.get("correlationId"));
    }
}
