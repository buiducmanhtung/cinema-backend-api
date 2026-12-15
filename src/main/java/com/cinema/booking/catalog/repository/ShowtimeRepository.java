package com.cinema.booking.catalog.repository;

import com.cinema.booking.catalog.entity.Showtime;
import com.cinema.booking.catalog.enums.ShowtimeStatus;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ShowtimeRepository extends JpaRepository<Showtime, Long> {

    boolean existsByMovieId(Long movieId);

    boolean existsByMovieIdAndStatusAndStartTimeAfter(Long movieId, ShowtimeStatus status, Instant now);

    @Query("""
            SELECT s FROM Showtime s
            WHERE s.screen.id = :screenId
              AND s.status = com.cinema.booking.catalog.enums.ShowtimeStatus.SCHEDULED
              AND (:excludeId IS NULL OR s.id <> :excludeId)
              AND s.startTime < :endTime
              AND s.endTime > :startTime
            """)
    List<Showtime> findOverlappingShowtimes(
            @Param("screenId") Long screenId,
            @Param("startTime") Instant startTime,
            @Param("endTime") Instant endTime,
            @Param("excludeId") Long excludeId);

    @Query("""
            SELECT s FROM Showtime s
            JOIN FETCH s.movie m
            JOIN FETCH s.screen sc
            JOIN FETCH sc.cinema c
            WHERE s.status = com.cinema.booking.catalog.enums.ShowtimeStatus.SCHEDULED
              AND s.startTime >= :openCutoff
              AND s.startTime >= :fromTime
              AND s.startTime < :toTime
              AND (:movieId IS NULL OR m.id = :movieId)
              AND (:cinemaId IS NULL OR c.id = :cinemaId)
            ORDER BY s.startTime ASC
            """)
    List<Showtime> findOpenShowtimes(
            @Param("movieId") Long movieId,
            @Param("cinemaId") Long cinemaId,
            @Param("fromTime") Instant fromTime,
            @Param("toTime") Instant toTime,
            @Param("openCutoff") Instant openCutoff);
}
