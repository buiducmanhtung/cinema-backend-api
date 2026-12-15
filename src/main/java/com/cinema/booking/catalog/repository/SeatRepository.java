package com.cinema.booking.catalog.repository;

import com.cinema.booking.catalog.entity.Seat;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SeatRepository extends JpaRepository<Seat, Long> {

    List<Seat> findByScreenIdOrderByRowLabelAscColNumberAsc(Long screenId);

    List<Seat> findByScreenIdAndIdIn(Long screenId, Collection<Long> ids);

    long countByScreenIdAndActiveTrue(Long screenId);
}
