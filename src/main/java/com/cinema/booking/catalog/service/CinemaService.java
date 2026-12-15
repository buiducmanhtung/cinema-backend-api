package com.cinema.booking.catalog.service;

import com.cinema.booking.catalog.dto.CinemaRequest;
import com.cinema.booking.catalog.dto.CinemaResponse;
import com.cinema.booking.catalog.entity.Cinema;
import com.cinema.booking.catalog.entity.Screen;
import com.cinema.booking.catalog.mapper.CatalogMapper;
import com.cinema.booking.catalog.repository.CinemaRepository;
import com.cinema.booking.catalog.repository.ScreenRepository;
import com.cinema.booking.common.exception.BusinessException;
import com.cinema.booking.common.exception.ErrorCode;
import com.cinema.booking.report.service.AuditLogService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CinemaService {

    private final CinemaRepository cinemaRepository;
    private final ScreenRepository screenRepository;
    private final CatalogMapper catalogMapper;
    private final AuditLogService auditLogService;

    @Transactional(readOnly = true)
    public List<CinemaResponse> listCinemas(String city) {
        List<Cinema> cinemas = (city == null || city.isBlank())
                ? cinemaRepository.findByActiveTrueOrderByNameAsc()
                : cinemaRepository.findByCityIgnoreCaseAndActiveTrueOrderByNameAsc(city.trim());
        return cinemas.stream()
                .map(c -> catalogMapper.toCinemaResponse(c, screenRepository.findByCinemaIdOrderByNameAsc(c.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public CinemaResponse getCinema(Long id) {
        Cinema cinema = cinemaRepository
                .findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Không tìm thấy rạp chiếu"));
        List<Screen> screens = screenRepository.findByCinemaIdOrderByNameAsc(id);
        return catalogMapper.toCinemaResponse(cinema, screens);
    }

    @Transactional
    public CinemaResponse createCinema(Long adminId, CinemaRequest request) {
        Cinema cinema = Cinema.builder()
                .name(request.name().trim())
                .address(request.address().trim())
                .city(request.city().trim())
                .phone(request.phone())
                .active(request.active() == null || request.active())
                .build();
        Cinema saved = cinemaRepository.save(cinema);
        auditLogService.record(adminId, "CREATE_CINEMA", "CINEMA", String.valueOf(saved.getId()), saved.getName());
        return catalogMapper.toCinemaResponse(saved, List.of());
    }

    @Transactional
    public CinemaResponse updateCinema(Long adminId, Long id, CinemaRequest request) {
        Cinema cinema = cinemaRepository
                .findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Không tìm thấy rạp chiếu"));
        cinema.setName(request.name().trim());
        cinema.setAddress(request.address().trim());
        cinema.setCity(request.city().trim());
        cinema.setPhone(request.phone());
        if (request.active() != null) {
            cinema.setActive(request.active());
        }
        Cinema saved = cinemaRepository.save(cinema);
        auditLogService.record(adminId, "UPDATE_CINEMA", "CINEMA", String.valueOf(saved.getId()), saved.getName());
        return catalogMapper.toCinemaResponse(saved, screenRepository.findByCinemaIdOrderByNameAsc(id));
    }
}
