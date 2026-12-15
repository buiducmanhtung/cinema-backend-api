package com.cinema.booking.catalog.controller;

import com.cinema.booking.catalog.dto.CinemaResponse;
import com.cinema.booking.catalog.service.CinemaService;
import com.cinema.booking.common.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/cinemas")
@RequiredArgsConstructor
@Tag(name = "Catalog - Cinemas", description = "Danh sách và chi tiết rạp chiếu")
public class CinemaController {

    private final CinemaService cinemaService;

    @GetMapping
    @Operation(summary = "Danh sách rạp chiếu (lọc theo thành phố)")
    public ResponseEntity<ApiResponse<List<CinemaResponse>>> listCinemas(
            @RequestParam(required = false) String city) {
        return ResponseEntity.ok(ApiResponse.of(cinemaService.listCinemas(city)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Chi tiết rạp chiếu kèm danh sách phòng")
    public ResponseEntity<ApiResponse<CinemaResponse>> getCinema(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.of(cinemaService.getCinema(id)));
    }
}
