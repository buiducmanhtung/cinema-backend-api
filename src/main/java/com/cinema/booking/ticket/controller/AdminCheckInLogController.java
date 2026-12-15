package com.cinema.booking.ticket.controller;

import com.cinema.booking.common.dto.ApiResponse;
import com.cinema.booking.common.util.PaginationUtil;
import com.cinema.booking.ticket.dto.CheckInLogResponse;
import com.cinema.booking.ticket.service.CheckInService;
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
@RequestMapping("/api/v1/admin/check-in-logs")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Tag(name = "Admin - Check-in Logs", description = "Tra cứu nhật ký soát vé")
public class AdminCheckInLogController {

    private final CheckInService checkInService;

    @GetMapping
    @Operation(summary = "Danh sách lịch sử soát vé (có thể lọc theo ticketId)")
    public ResponseEntity<ApiResponse<List<CheckInLogResponse>>> listCheckInLogs(
            @RequestParam(required = false) Long ticketId,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer limit) {
        Page<CheckInLogResponse> result =
                checkInService.listCheckInLogs(ticketId, PaginationUtil.toPageable(page, limit));
        return ResponseEntity.ok(ApiResponse.of(result.getContent(), PaginationUtil.toMeta(result)));
    }
}
