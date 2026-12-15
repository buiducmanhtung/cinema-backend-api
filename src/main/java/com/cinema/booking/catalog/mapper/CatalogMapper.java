package com.cinema.booking.catalog.mapper;

import com.cinema.booking.catalog.dto.CinemaResponse;
import com.cinema.booking.catalog.dto.MovieResponse;
import com.cinema.booking.catalog.dto.ScreenResponse;
import com.cinema.booking.catalog.dto.ShowtimeResponse;
import com.cinema.booking.catalog.entity.Cinema;
import com.cinema.booking.catalog.entity.Movie;
import com.cinema.booking.catalog.entity.Screen;
import com.cinema.booking.catalog.entity.Showtime;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class CatalogMapper {

    public MovieResponse toMovieResponse(Movie movie) {
        return new MovieResponse(
                movie.getId(),
                movie.getTitle(),
                movie.getDescription(),
                movie.getDurationMinutes(),
                movie.getGenre(),
                movie.getReleaseDate(),
                movie.getAgeRating(),
                movie.getStatus(),
                movie.getPosterUrl(),
                movie.getTrailerUrl(),
                movie.getCreatedAt());
    }

    public ScreenResponse toScreenResponse(Screen screen) {
        return new ScreenResponse(
                screen.getId(),
                screen.getCinema().getId(),
                screen.getName(),
                screen.getRowsCount(),
                screen.getColsCount(),
                screen.getTotalSeats(),
                screen.isActive());
    }

    public CinemaResponse toCinemaResponse(Cinema cinema, List<Screen> screens) {
        List<ScreenResponse> screenResponses = screens == null
                ? List.of()
                : screens.stream().map(this::toScreenResponse).toList();
        return new CinemaResponse(
                cinema.getId(),
                cinema.getName(),
                cinema.getAddress(),
                cinema.getCity(),
                cinema.getPhone(),
                cinema.isActive(),
                screenResponses);
    }

    public ShowtimeResponse toShowtimeResponse(Showtime showtime, Long availableSeats) {
        return new ShowtimeResponse(
                showtime.getId(),
                showtime.getMovie().getId(),
                showtime.getMovie().getTitle(),
                showtime.getScreen().getCinema().getId(),
                showtime.getScreen().getCinema().getName(),
                showtime.getScreen().getId(),
                showtime.getScreen().getName(),
                showtime.getStartTime(),
                showtime.getEndTime(),
                showtime.getBasePrice(),
                showtime.getFormat(),
                showtime.getLanguageType(),
                showtime.getStatus(),
                availableSeats);
    }
}
