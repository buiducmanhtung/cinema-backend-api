package com.cinema.booking.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.cinema.booking.catalog.dto.BulkShowtimeRequest;
import com.cinema.booking.catalog.dto.BulkShowtimeResponse;
import com.cinema.booking.catalog.dto.ShowtimeResponse;
import com.cinema.booking.catalog.entity.Cinema;
import com.cinema.booking.catalog.entity.Movie;
import com.cinema.booking.catalog.entity.Screen;
import com.cinema.booking.catalog.entity.Showtime;
import com.cinema.booking.catalog.enums.BulkMode;
import com.cinema.booking.catalog.enums.LanguageType;
import com.cinema.booking.catalog.enums.MovieStatus;
import com.cinema.booking.catalog.enums.ShowtimeFormat;
import com.cinema.booking.catalog.enums.ShowtimeStatus;
import com.cinema.booking.catalog.mapper.CatalogMapper;
import com.cinema.booking.catalog.repository.MovieRepository;
import com.cinema.booking.catalog.repository.ScreenRepository;
import com.cinema.booking.catalog.repository.ShowtimeRepository;
import com.cinema.booking.catalog.service.BulkShowtimeService;
import com.cinema.booking.catalog.service.ShowtimeService;
import com.cinema.booking.common.exception.BusinessException;
import com.cinema.booking.common.exception.ErrorCode;
import com.cinema.booking.config.BusinessProperties;
import com.cinema.booking.report.service.AuditLogService;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class BulkShowtimeServiceTest {

    @Mock
    private MovieRepository movieRepository;

    @Mock
    private ScreenRepository screenRepository;

    @Mock
    private ShowtimeRepository showtimeRepository;

    @Mock
    private ShowtimeService showtimeService;

    @Mock
    private CatalogMapper catalogMapper;

    @Mock
    private AuditLogService auditLogService;

    private BulkShowtimeService bulkShowtimeService;
    private Movie movie;
    private Screen screen;

    @BeforeEach
    void setUp() {
        BusinessProperties properties = new BusinessProperties();
        bulkShowtimeService = new BulkShowtimeService(
                movieRepository,
                screenRepository,
                showtimeRepository,
                showtimeService,
                catalogMapper,
                auditLogService,
                properties);

        movie = Movie.builder()
                .id(1L)
                .title("Test Movie")
                .durationMinutes(120)
                .status(MovieStatus.NOW_SHOWING)
                .build();

        Cinema cinema = Cinema.builder().id(1L).name("Cinema HN").build();
        screen = Screen.builder()
                .id(10L)
                .cinema(cinema)
                .name("Screen 1")
                .totalSeats(80)
                .build();
    }

    @Test
    void allOrNothingShouldThrowShowtimeOverlapOnDbConflictAndSaveNothing() {
        Instant slot1 = Instant.parse("2026-06-20T03:00:00Z");
        Instant slot2 = Instant.parse("2026-06-20T07:00:00Z");
        stubCommonLookups();
        when(showtimeRepository.findOverlappingShowtimes(eq(10L), eq(slot1), any(), isNull()))
                .thenReturn(List.of());
        when(showtimeRepository.findOverlappingShowtimes(eq(10L), eq(slot2), any(), isNull()))
                .thenReturn(List.of(Showtime.builder().id(99L).build()));

        BulkShowtimeRequest request = new BulkShowtimeRequest(
                1L, 10L, 95_000L, ShowtimeFormat.TWO_D, LanguageType.SUBTITLED,
                List.of(slot1, slot2), BulkMode.ALL_OR_NOTHING);

        assertThatThrownBy(() -> bulkShowtimeService.createBulkShowtimes(100L, request))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(ErrorCode.SHOWTIME_OVERLAP);

        verify(showtimeRepository, never()).saveAll(anyList());
    }

    @Test
    void allOrNothingShouldThrowShowtimeOverlapOnIntraRequestConflictAndSaveNothing() {
        // Duration 120 + cleanup 15 = 135 min; second slot starts 60 min later -> intra-request overlap
        Instant slot1 = Instant.parse("2026-06-20T03:00:00Z");
        Instant slot2 = Instant.parse("2026-06-20T04:00:00Z");
        stubCommonLookups();
        when(showtimeRepository.findOverlappingShowtimes(eq(10L), eq(slot1), any(), isNull()))
                .thenReturn(List.of());

        BulkShowtimeRequest request = new BulkShowtimeRequest(
                1L, 10L, 95_000L, ShowtimeFormat.TWO_D, LanguageType.SUBTITLED,
                List.of(slot1, slot2), BulkMode.ALL_OR_NOTHING);

        assertThatThrownBy(() -> bulkShowtimeService.createBulkShowtimes(100L, request))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(ErrorCode.SHOWTIME_OVERLAP);

        verify(showtimeRepository, never()).saveAll(anyList());
    }

    @Test
    void skipConflictsShouldSaveValidSlotsAndReturnSkippedList() {
        Instant validSlot1 = Instant.parse("2026-06-20T03:00:00Z");
        Instant intraConflictSlot = Instant.parse("2026-06-20T04:00:00Z");
        Instant dbConflictSlot = Instant.parse("2026-06-20T07:00:00Z");
        Instant validSlot2 = Instant.parse("2026-06-20T11:00:00Z");

        stubCommonLookups();
        when(showtimeRepository.findOverlappingShowtimes(eq(10L), eq(validSlot1), any(), isNull()))
                .thenReturn(List.of());
        when(showtimeRepository.findOverlappingShowtimes(eq(10L), eq(dbConflictSlot), any(), isNull()))
                .thenReturn(List.of(Showtime.builder().id(88L).build()));
        when(showtimeRepository.findOverlappingShowtimes(eq(10L), eq(validSlot2), any(), isNull()))
                .thenReturn(List.of());

        when(showtimeRepository.saveAll(anyList())).thenAnswer(inv -> {
            List<Showtime> list = inv.getArgument(0);
            for (int i = 0; i < list.size(); i++) {
                list.get(i).setId(1000L + i);
            }
            return list;
        });
        when(catalogMapper.toShowtimeResponse(any(Showtime.class), anyLong())).thenAnswer(inv -> {
            Showtime s = inv.getArgument(0);
            long seats = inv.getArgument(1);
            return new ShowtimeResponse(
                    s.getId(), 1L, "Test Movie", 1L, "Cinema HN", 10L, "Screen 1",
                    s.getStartTime(), s.getEndTime(), s.getBasePrice(), s.getFormat(),
                    s.getLanguageType(), ShowtimeStatus.SCHEDULED, seats);
        });

        BulkShowtimeRequest request = new BulkShowtimeRequest(
                1L, 10L, 95_000L, ShowtimeFormat.TWO_D, LanguageType.SUBTITLED,
                List.of(validSlot1, intraConflictSlot, dbConflictSlot, validSlot2),
                BulkMode.SKIP_CONFLICTS);

        BulkShowtimeResponse response = bulkShowtimeService.createBulkShowtimes(100L, request);

        assertThat(response.created()).hasSize(2);
        assertThat(response.created())
                .extracting(ShowtimeResponse::startTime)
                .containsExactly(validSlot1, validSlot2);
        assertThat(response.skipped()).hasSize(2);
        assertThat(response.skipped())
                .extracting(BulkShowtimeResponse.SkippedSlot::startTime)
                .containsExactly(intraConflictSlot, dbConflictSlot);
        verify(showtimeRepository).saveAll(anyList());
    }

    @Test
    void shouldThrowValidationErrorWhenExceeding50Slots() {
        Instant base = Instant.parse("2026-06-20T01:00:00Z");
        List<Instant> fiftyOneSlots = IntStream.range(0, 51)
                .mapToObj(i -> base.plus(i * 4L, ChronoUnit.HOURS))
                .toList();

        BulkShowtimeRequest request = new BulkShowtimeRequest(
                1L, 10L, 95_000L, ShowtimeFormat.TWO_D, LanguageType.SUBTITLED,
                fiftyOneSlots, BulkMode.ALL_OR_NOTHING);

        assertThatThrownBy(() -> bulkShowtimeService.createBulkShowtimes(100L, request))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(ErrorCode.VALIDATION_ERROR);

        verify(showtimeRepository, never()).saveAll(anyList());
    }

    private void stubCommonLookups() {
        when(movieRepository.findByIdAndDeletedAtIsNull(1L)).thenReturn(Optional.of(movie));
        when(screenRepository.findById(10L)).thenReturn(Optional.of(screen));
        when(showtimeService.calculateEndTime(any(Instant.class), anyInt()))
                .thenAnswer(inv -> {
                    Instant start = inv.getArgument(0);
                    int duration = inv.getArgument(1);
                    return start.plus(duration + 15L, ChronoUnit.MINUTES);
                });
    }
}
