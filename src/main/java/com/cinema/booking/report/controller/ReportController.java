package com.cinema.booking.report.controller;

import com.cinema.booking.common.dto.ApiResponse;
import com.cinema.booking.report.dto.OccupancyItemResponse;
import com.cinema.booking.report.dto.RevenueReportResponse;
import com.cinema.booking.report.service.ReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/reports")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Tag(name = "Admin - Reports", description = "Báo cáo doanh thu và tỷ lệ lấp đầy ghế")
public class ReportController {

    private final ReportService reportService;

    @GetMapping("/revenue")
    @Operation(summary = "Báo cáo doanh thu theo ngày, phim hoặc rạp (UTC+7)")
    public ResponseEntity<ApiResponse<RevenueReportResponse>> getRevenueReport(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false, defaultValue = "day") String groupBy,
            @RequestParam(required = false) Long movieId,
            @RequestParam(required = false) Long cinemaId) {
        return ResponseEntity.ok(ApiResponse.of(
                reportService.getRevenueReport(from, to, groupBy, movieId, cinemaId)));
    }

    @GetMapping("/occupancy")
    @Operation(summary = "Báo cáo tỷ lệ lấp đầy ghế của các suất chiếu")
    public ResponseEntity<ApiResponse<List<OccupancyItemResponse>>> getOccupancyReport(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Long cinemaId,
            @RequestParam(required = false) Long movieId) {
        return ResponseEntity.ok(ApiResponse.of(
                reportService.getOccupancyReport(from, to, cinemaId, movieId)));
    }
}
