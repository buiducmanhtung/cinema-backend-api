package com.cinema.booking.report.service;

import com.cinema.booking.report.dto.AuditLogResponse;
import com.cinema.booking.report.entity.AuditLog;
import com.cinema.booking.report.mapper.AuditLogMapper;
import com.cinema.booking.report.repository.AuditLogRepository;
import com.cinema.booking.user.entity.User;
import com.cinema.booking.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;
    private final UserRepository userRepository;
    private final AuditLogMapper auditLogMapper;

    @Transactional
    public void record(Long actorId, String action, String entityType, String entityId, String payload) {
        User actor = userRepository.getReferenceById(actorId);
        AuditLog entry = AuditLog.builder()
                .actor(actor)
                .action(action)
                .entityType(entityType)
                .entityId(entityId)
                .payload(payload)
                .build();
        auditLogRepository.save(entry);
    }

    @Transactional(readOnly = true)
    public Page<AuditLogResponse> listAuditLogs(String entityType, String entityId, Pageable pageable) {
        Page<AuditLog> page = (entityType != null && entityId != null)
                ? auditLogRepository.findByEntityTypeAndEntityIdOrderByCreatedAtDesc(entityType, entityId, pageable)
                : auditLogRepository.findAllByOrderByCreatedAtDesc(pageable);
        return page.map(auditLogMapper::toResponse);
    }
}
