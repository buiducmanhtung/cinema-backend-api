package com.cinema.booking.catalog.service;

import com.cinema.booking.catalog.dto.MovieRequest;
import com.cinema.booking.catalog.dto.MovieResponse;
import com.cinema.booking.catalog.entity.Movie;
import com.cinema.booking.catalog.enums.MovieStatus;
import com.cinema.booking.catalog.enums.ShowtimeStatus;
import com.cinema.booking.catalog.mapper.CatalogMapper;
import com.cinema.booking.catalog.repository.MovieRepository;
import com.cinema.booking.catalog.repository.ShowtimeRepository;
import com.cinema.booking.common.exception.BusinessException;
import com.cinema.booking.common.exception.ErrorCode;
import com.cinema.booking.report.service.AuditLogService;
import java.time.Clock;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MovieService {

    private final MovieRepository movieRepository;
    private final ShowtimeRepository showtimeRepository;
    private final CatalogMapper catalogMapper;
    private final AuditLogService auditLogService;
    private final Clock clock;

    @Transactional(readOnly = true)
    public Page<MovieResponse> listMovies(MovieStatus status, String genre, String keyword, Pageable pageable) {
        return movieRepository
                .searchActiveMovies(status, genre, keyword, pageable)
                .map(catalogMapper::toMovieResponse);
    }

    @Transactional(readOnly = true)
    @Cacheable(value = "movies", key = "#id")
    public MovieResponse getMovie(Long id) {
        Movie movie = movieRepository
                .findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Không tìm thấy phim"));
        return catalogMapper.toMovieResponse(movie);
    }

    @Transactional
    @CacheEvict(value = "movies", allEntries = true)
    public MovieResponse createMovie(Long adminId, MovieRequest request) {
        Movie movie = Movie.builder()
                .title(request.title().trim())
                .description(request.description())
                .durationMinutes(request.durationMinutes())
                .genre(request.genre().trim())
                .releaseDate(request.releaseDate())
                .ageRating(request.ageRating())
                .status(request.status())
                .posterUrl(request.posterUrl())
                .trailerUrl(request.trailerUrl())
                .build();
        Movie saved = movieRepository.save(movie);
        auditLogService.record(adminId, "CREATE_MOVIE", "MOVIE", String.valueOf(saved.getId()), saved.getTitle());
        return catalogMapper.toMovieResponse(saved);
    }

    @Transactional
    @CacheEvict(value = "movies", allEntries = true)
    public MovieResponse updateMovie(Long adminId, Long id, MovieRequest request) {
        Movie movie = movieRepository
                .findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Không tìm thấy phim"));

        if (request.status() == MovieStatus.ENDED
                && showtimeRepository.existsByMovieIdAndStatusAndStartTimeAfter(
                        id, ShowtimeStatus.SCHEDULED, Instant.now(clock))) {
            throw new BusinessException(
                    ErrorCode.MOVIE_HAS_SHOWTIMES,
                    "Không thể chuyển phim sang ENDED vì vẫn còn suất chiếu trong tương lai");
        }

        movie.setTitle(request.title().trim());
        movie.setDescription(request.description());
        movie.setDurationMinutes(request.durationMinutes());
        movie.setGenre(request.genre().trim());
        movie.setReleaseDate(request.releaseDate());
        movie.setAgeRating(request.ageRating());
        movie.setStatus(request.status());
        movie.setPosterUrl(request.posterUrl());
        movie.setTrailerUrl(request.trailerUrl());

        Movie saved = movieRepository.save(movie);
        auditLogService.record(adminId, "UPDATE_MOVIE", "MOVIE", String.valueOf(saved.getId()), saved.getTitle());
        return catalogMapper.toMovieResponse(saved);
    }

    @Transactional
    @CacheEvict(value = "movies", allEntries = true)
    public void softDeleteMovie(Long adminId, Long id) {
        Movie movie = movieRepository
                .findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Không tìm thấy phim"));

        if (showtimeRepository.existsByMovieId(id)) {
            throw new BusinessException(ErrorCode.MOVIE_HAS_SHOWTIMES, "Không thể xóa phim đã có suất chiếu");
        }

        movie.setDeletedAt(Instant.now(clock));
        movieRepository.save(movie);
        auditLogService.record(adminId, "DELETE_MOVIE", "MOVIE", String.valueOf(id), movie.getTitle());
    }
}
