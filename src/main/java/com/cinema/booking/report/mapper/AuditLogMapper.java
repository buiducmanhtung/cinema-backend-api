package com.cinema.booking.report.mapper;

import com.cinema.booking.report.dto.AuditLogResponse;
import com.cinema.booking.report.entity.AuditLog;
import org.springframework.stereotype.Component;

@Component
public class AuditLogMapper {

    public AuditLogResponse toResponse(AuditLog log) {
        return new AuditLogResponse(
                log.getId(),
                log.getActor().getId(),
                log.getActor().getEmail(),
                log.getAction(),
                log.getEntityType(),
                log.getEntityId(),
                log.getPayload(),
                log.getCreatedAt());
    }
}
