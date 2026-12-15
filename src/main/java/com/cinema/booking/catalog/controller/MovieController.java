package com.cinema.booking.catalog.controller;

import com.cinema.booking.catalog.dto.MovieResponse;
import com.cinema.booking.catalog.enums.MovieStatus;
import com.cinema.booking.catalog.service.MovieService;
import com.cinema.booking.common.dto.ApiResponse;
import com.cinema.booking.common.util.PaginationUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/movies")
@RequiredArgsConstructor
@Tag(name = "Catalog - Movies", description = "Danh sách và chi tiết phim")
public class MovieController {

    private final MovieService movieService;

    @GetMapping
    @Operation(summary = "Danh sách phim phân trang, lọc theo trạng thái, thể loại, từ khóa")
    public ResponseEntity<ApiResponse<List<MovieResponse>>> listMovies(
            @RequestParam(required = false) MovieStatus status,
            @RequestParam(required = false) String genre,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer limit,
            @RequestParam(defaultValue = "releaseDate") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir) {
        Sort.Direction direction = "asc".equalsIgnoreCase(sortDir) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Page<MovieResponse> result = movieService.listMovies(
                status, genre, q, PaginationUtil.toPageable(page, limit, Sort.by(direction, sortBy)));
        return ResponseEntity.ok(ApiResponse.of(result.getContent(), PaginationUtil.toMeta(result)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Chi tiết phim")
    public ResponseEntity<ApiResponse<MovieResponse>> getMovie(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.of(movieService.getMovie(id)));
    }
}
