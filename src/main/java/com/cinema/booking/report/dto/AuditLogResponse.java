package com.cinema.booking.report.dto;

import java.time.Instant;

public record AuditLogResponse(
        Long id,
        Long actorId,
        String actorEmail,
        String action,
        String entityType,
        String entityId,
        String payload,
        Instant createdAt
) {
}
