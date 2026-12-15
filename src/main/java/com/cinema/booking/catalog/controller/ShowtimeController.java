package com.cinema.booking.catalog.controller;

import com.cinema.booking.auth.security.UserPrincipal;
import com.cinema.booking.catalog.dto.SeatMapResponse;
import com.cinema.booking.catalog.dto.ShowtimeResponse;
import com.cinema.booking.catalog.service.ShowtimeService;
import com.cinema.booking.common.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/showtimes")
@RequiredArgsConstructor
@Tag(name = "Catalog - Showtimes", description = "Lịch chiếu phim và sơ đồ ghế")
public class ShowtimeController {

    private final ShowtimeService showtimeService;

    @GetMapping
    @Operation(summary = "Danh sách suất chiếu còn mở bán theo phim, rạp và ngày (UTC+7)")
    public ResponseEntity<ApiResponse<List<ShowtimeResponse>>> listShowtimes(
            @RequestParam(required = false) Long movieId,
            @RequestParam(required = false) Long cinemaId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.ok(ApiResponse.of(showtimeService.listOpenShowtimes(movieId, cinemaId, date)));
    }

    @GetMapping("/{id}/seats")
    @Operation(summary = "Xem sơ đồ ghế, trạng thái và giá từng ghế của suất chiếu")
    public ResponseEntity<ApiResponse<SeatMapResponse>> getSeatMap(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        Long userId = principal != null ? principal.getId() : null;
        return ResponseEntity.ok(ApiResponse.of(showtimeService.getSeatMap(id, userId)));
    }
}
