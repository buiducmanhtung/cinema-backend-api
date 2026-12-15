package com.cinema.booking.catalog.repository;

import com.cinema.booking.catalog.entity.Movie;
import com.cinema.booking.catalog.enums.MovieStatus;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MovieRepository extends JpaRepository<Movie, Long> {

    Optional<Movie> findByIdAndDeletedAtIsNull(Long id);

    @Query("""
            SELECT m FROM Movie m
            WHERE m.deletedAt IS NULL
              AND (:status IS NULL OR m.status = :status)
              AND (:genre IS NULL OR LOWER(m.genre) LIKE LOWER(CONCAT('%', :genre, '%')))
              AND (:keyword IS NULL OR LOWER(m.title) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(m.description) LIKE LOWER(CONCAT('%', :keyword, '%')))
            """)
    Page<Movie> searchActiveMovies(
            @Param("status") MovieStatus status,
            @Param("genre") String genre,
            @Param("keyword") String keyword,
            Pageable pageable);
}
