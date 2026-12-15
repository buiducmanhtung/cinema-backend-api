package com.cinema.booking.catalog.repository;

import com.cinema.booking.catalog.entity.Cinema;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CinemaRepository extends JpaRepository<Cinema, Long> {

    List<Cinema> findByActiveTrueOrderByNameAsc();

    List<Cinema> findByCityIgnoreCaseAndActiveTrueOrderByNameAsc(String city);
}
