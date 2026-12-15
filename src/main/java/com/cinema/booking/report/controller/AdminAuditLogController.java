package com.cinema.booking.report.controller;

import com.cinema.booking.common.dto.ApiResponse;
import com.cinema.booking.common.util.PaginationUtil;
import com.cinema.booking.report.dto.AuditLogResponse;
import com.cinema.booking.report.service.AuditLogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/audit-logs")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Tag(name = "Admin - Audit Logs", description = "Tra cứu nhật ký thao tác quản trị")
public class AdminAuditLogController {

    private final AuditLogService auditLogService;

    @GetMapping
    @Operation(summary = "Danh sách nhật ký thao tác quản trị phân trang")
    public ResponseEntity<ApiResponse<List<AuditLogResponse>>> listAuditLogs(
            @RequestParam(required = false) String entityType,
            @RequestParam(required = false) String entityId,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer limit) {
        Page<AuditLogResponse> result =
                auditLogService.listAuditLogs(entityType, entityId, PaginationUtil.toPageable(page, limit));
        return ResponseEntity.ok(ApiResponse.of(result.getContent(), PaginationUtil.toMeta(result)));
    }
}
