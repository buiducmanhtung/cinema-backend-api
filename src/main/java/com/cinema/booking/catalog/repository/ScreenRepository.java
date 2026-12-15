package com.cinema.booking.catalog.repository;

import com.cinema.booking.catalog.entity.Screen;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ScreenRepository extends JpaRepository<Screen, Long> {

    List<Screen> findByCinemaIdOrderByNameAsc(Long cinemaId);

    boolean existsByCinemaIdAndNameIgnoreCase(Long cinemaId, String name);
}
