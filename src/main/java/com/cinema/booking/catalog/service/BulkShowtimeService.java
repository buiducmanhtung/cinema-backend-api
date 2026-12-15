package com.cinema.booking.catalog.service;

import com.cinema.booking.catalog.dto.BulkShowtimeRequest;
import com.cinema.booking.catalog.dto.BulkShowtimeResponse;
import com.cinema.booking.catalog.dto.ShowtimeResponse;
import com.cinema.booking.catalog.entity.Movie;
import com.cinema.booking.catalog.entity.Screen;
import com.cinema.booking.catalog.entity.Showtime;
import com.cinema.booking.catalog.enums.BulkMode;
import com.cinema.booking.catalog.enums.MovieStatus;
import com.cinema.booking.catalog.enums.ShowtimeStatus;
import com.cinema.booking.catalog.mapper.CatalogMapper;
import com.cinema.booking.catalog.repository.MovieRepository;
import com.cinema.booking.catalog.repository.ScreenRepository;
import com.cinema.booking.catalog.repository.ShowtimeRepository;
import com.cinema.booking.common.exception.BusinessException;
import com.cinema.booking.common.exception.ErrorCode;
import com.cinema.booking.config.BusinessProperties;
import com.cinema.booking.report.service.AuditLogService;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class BulkShowtimeService {

    private final MovieRepository movieRepository;
    private final ScreenRepository screenRepository;
    private final ShowtimeRepository showtimeRepository;
    private final ShowtimeService showtimeService;
    private final CatalogMapper catalogMapper;
    private final AuditLogService auditLogService;
    private final BusinessProperties properties;

    @Transactional
    @CacheEvict(value = "showtimes", allEntries = true)
    public BulkShowtimeResponse createBulkShowtimes(Long adminId, BulkShowtimeRequest request) {
        int maxBulk = properties.getBusiness().getMaxBulkShowtimes();
        if (request.startTimes().size() > maxBulk) {
            throw new BusinessException(
                    ErrorCode.VALIDATION_ERROR, "Tối đa " + maxBulk + " suất chiếu trong một yêu cầu hàng loạt");
        }

        Movie movie = movieRepository
                .findByIdAndDeletedAtIsNull(request.movieId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Không tìm thấy phim"));
        if (movie.getStatus() == MovieStatus.ENDED) {
            throw new BusinessException(ErrorCode.CONFLICT, "Không thể tạo suất chiếu cho phim ENDED");
        }

        Screen screen = screenRepository
                .findById(request.screenId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Không tìm thấy phòng chiếu"));

        BulkMode mode = request.mode() != null ? request.mode() : BulkMode.ALL_OR_NOTHING;
        List<Instant> sortedStarts = request.startTimes().stream()
                .sorted(Comparator.naturalOrder())
                .toList();

        List<Showtime> accepted = new ArrayList<>();
        List<BulkShowtimeResponse.SkippedSlot> skipped = new ArrayList<>();

        for (Instant start : sortedStarts) {
            Instant end = showtimeService.calculateEndTime(start, movie.getDurationMinutes());

            boolean intraConflict = accepted.stream()
                    .anyMatch(s -> s.getStartTime().isBefore(end) && s.getEndTime().isAfter(start));
            if (intraConflict) {
                skipped.add(new BulkShowtimeResponse.SkippedSlot(start, "Trùng khung giờ với suất khác trong cùng yêu cầu"));
                continue;
            }

            boolean dbConflict = !showtimeRepository
                    .findOverlappingShowtimes(screen.getId(), start, end, null)
                    .isEmpty();
            if (dbConflict) {
                skipped.add(new BulkShowtimeResponse.SkippedSlot(start, "Trùng khung giờ với suất chiếu đã có trong phòng"));
                continue;
            }

            accepted.add(Showtime.builder()
                    .movie(movie)
                    .screen(screen)
                    .startTime(start)
                    .endTime(end)
                    .basePrice(request.basePrice())
                    .format(request.format())
                    .languageType(request.languageType())
                    .status(ShowtimeStatus.SCHEDULED)
                    .build());
        }

        if (mode == BulkMode.ALL_OR_NOTHING && !skipped.isEmpty()) {
            List<Map<String, Object>> details = skipped.stream()
                    .map(slot -> Map.<String, Object>of(
                            "startTime", slot.startTime().toString(),
                            "reason", slot.reason()))
                    .toList();
            throw new BusinessException(
                    ErrorCode.SHOWTIME_OVERLAP,
                    "Có " + skipped.size() + " suất chiếu bị trùng khung giờ (chế độ ALL_OR_NOTHING)",
                    details);
        }

        List<Showtime> saved = showtimeRepository.saveAll(accepted);
        auditLogService.record(
                adminId,
                "CREATE_SHOWTIMES_BULK",
                "SHOWTIME",
                String.valueOf(screen.getId()),
                "mode=" + mode + ",created=" + saved.size() + ",skipped=" + skipped.size());

        List<ShowtimeResponse> createdResponses = saved.stream()
                .map(s -> catalogMapper.toShowtimeResponse(s, (long) screen.getTotalSeats()))
                .toList();
        return new BulkShowtimeResponse(createdResponses, skipped);
    }
}
