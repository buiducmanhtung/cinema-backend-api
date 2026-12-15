package com.cinema.booking.catalog.controller;

import com.cinema.booking.auth.security.UserPrincipal;
import com.cinema.booking.catalog.dto.BulkShowtimeRequest;
import com.cinema.booking.catalog.dto.BulkShowtimeResponse;
import com.cinema.booking.catalog.dto.CinemaRequest;
import com.cinema.booking.catalog.dto.CinemaResponse;
import com.cinema.booking.catalog.dto.CreateScreenRequest;
import com.cinema.booking.catalog.dto.MovieRequest;
import com.cinema.booking.catalog.dto.MovieResponse;
import com.cinema.booking.catalog.dto.ScreenResponse;
import com.cinema.booking.catalog.dto.ShowtimeRequest;
import com.cinema.booking.catalog.dto.ShowtimeResponse;
import com.cinema.booking.catalog.dto.UpdateSeatRequest;
import com.cinema.booking.catalog.entity.Seat;
import com.cinema.booking.catalog.enums.SeatType;
import com.cinema.booking.catalog.service.BulkShowtimeService;
import com.cinema.booking.catalog.service.CinemaService;
import com.cinema.booking.catalog.service.MovieService;
import com.cinema.booking.catalog.service.ScreenSeatService;
import com.cinema.booking.catalog.service.ShowtimeService;
import com.cinema.booking.common.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Tag(name = "Admin - Catalog", description = "Quản lý phim, rạp, phòng chiếu, ghế và suất chiếu")
public class AdminCatalogController {

    private final MovieService movieService;
    private final CinemaService cinemaService;
    private final ScreenSeatService screenSeatService;
    private final ShowtimeService showtimeService;
    private final BulkShowtimeService bulkShowtimeService;

    @PostMapping("/movies")
    @Operation(summary = "Tạo phim mới")
    public ResponseEntity<ApiResponse<MovieResponse>> createMovie(
            @AuthenticationPrincipal UserPrincipal admin,
            @Valid @RequestBody MovieRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.of(movieService.createMovie(admin.getId(), request)));
    }

    @PutMapping("/movies/{id}")
    @Operation(summary = "Cập nhật thông tin phim")
    public ResponseEntity<ApiResponse<MovieResponse>> updateMovie(
            @AuthenticationPrincipal UserPrincipal admin,
            @PathVariable Long id,
            @Valid @RequestBody MovieRequest request) {
        return ResponseEntity.ok(ApiResponse.of(movieService.updateMovie(admin.getId(), id, request)));
    }

    @DeleteMapping("/movies/{id}")
    @Operation(summary = "Xóa mềm phim (nếu chưa có suất chiếu)")
    public ResponseEntity<Void> deleteMovie(
            @AuthenticationPrincipal UserPrincipal admin,
            @PathVariable Long id) {
        movieService.softDeleteMovie(admin.getId(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/cinemas")
    @Operation(summary = "Tạo rạp chiếu mới")
    public ResponseEntity<ApiResponse<CinemaResponse>> createCinema(
            @AuthenticationPrincipal UserPrincipal admin,
            @Valid @RequestBody CinemaRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.of(cinemaService.createCinema(admin.getId(), request)));
    }

    @PutMapping("/cinemas/{id}")
    @Operation(summary = "Cập nhật thông tin rạp chiếu")
    public ResponseEntity<ApiResponse<CinemaResponse>> updateCinema(
            @AuthenticationPrincipal UserPrincipal admin,
            @PathVariable Long id,
            @Valid @RequestBody CinemaRequest request) {
        return ResponseEntity.ok(ApiResponse.of(cinemaService.updateCinema(admin.getId(), id, request)));
    }

    @PostMapping("/screens")
    @Operation(summary = "Tạo phòng chiếu và tự động sinh sơ đồ ghế")
    public ResponseEntity<ApiResponse<ScreenResponse>> createScreen(
            @AuthenticationPrincipal UserPrincipal admin,
            @Valid @RequestBody CreateScreenRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.of(screenSeatService.createScreenWithSeats(admin.getId(), request)));
    }

    @PatchMapping("/seats/{seatId}")
    @Operation(summary = "Cập nhật loại ghế hoặc trạng thái kích hoạt của ghế")
    public ResponseEntity<ApiResponse<SeatUpdateResponse>> updateSeat(
            @AuthenticationPrincipal UserPrincipal admin,
            @PathVariable Long seatId,
            @Valid @RequestBody UpdateSeatRequest request) {
        Seat updated = screenSeatService.updateSeat(admin.getId(), seatId, request);
        SeatUpdateResponse response = new SeatUpdateResponse(
                updated.getId(),
                updated.getRowLabel(),
                updated.getColNumber(),
                updated.getSeatCode(),
                updated.getSeatType(),
                updated.isActive());
        return ResponseEntity.ok(ApiResponse.of(response));
    }

    @PostMapping("/showtimes")
    @Operation(summary = "Tạo suất chiếu mới (kiểm tra chống trùng giờ)")
    public ResponseEntity<ApiResponse<ShowtimeResponse>> createShowtime(
            @AuthenticationPrincipal UserPrincipal admin,
            @Valid @RequestBody ShowtimeRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.of(showtimeService.createShowtime(admin.getId(), request)));
    }

    @PutMapping("/showtimes/{id}")
    @Operation(summary = "Cập nhật suất chiếu (chỉ khi chưa có đơn đặt)")
    public ResponseEntity<ApiResponse<ShowtimeResponse>> updateShowtime(
            @AuthenticationPrincipal UserPrincipal admin,
            @PathVariable Long id,
            @Valid @RequestBody ShowtimeRequest request) {
        return ResponseEntity.ok(ApiResponse.of(showtimeService.updateShowtime(admin.getId(), id, request)));
    }

    @PostMapping("/showtimes/{id}/cancel")
    @Operation(summary = "Hủy suất chiếu và xử lý các đơn đặt vé bị ảnh hưởng")
    public ResponseEntity<ApiResponse<Map<String, Object>>> cancelShowtime(
            @AuthenticationPrincipal UserPrincipal admin,
            @PathVariable Long id,
            @RequestBody(required = false) CancelShowtimeRequest request) {
        String reason = (request != null && request.reason() != null && !request.reason().isBlank())
                ? request.reason().trim()
                : "Admin hủy suất chiếu";
        showtimeService.cancelShowtime(admin.getId(), id, reason);
        return ResponseEntity.ok(ApiResponse.of(Map.of("showtimeId", id, "status", "CANCELLED")));
    }

    @PostMapping("/showtimes/bulk")
    @Operation(summary = "Tạo hàng loạt suất chiếu (ALL_OR_NOTHING hoặc SKIP_CONFLICTS)")
    public ResponseEntity<ApiResponse<BulkShowtimeResponse>> createBulkShowtimes(
            @AuthenticationPrincipal UserPrincipal admin,
            @Valid @RequestBody BulkShowtimeRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.of(bulkShowtimeService.createBulkShowtimes(admin.getId(), request)));
    }

    public record SeatUpdateResponse(
            Long id,
            String rowLabel,
            Integer colNumber,
            String seatCode,
            SeatType seatType,
            boolean active
    ) {
    }

    public record CancelShowtimeRequest(String reason) {
    }
}
