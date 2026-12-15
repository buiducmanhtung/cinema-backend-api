package com.cinema.booking.booking.service;

import com.cinema.booking.booking.dto.CreateHoldRequest;
import com.cinema.booking.booking.dto.HoldResponse;
import com.cinema.booking.booking.entity.BookingSeat;
import com.cinema.booking.booking.repository.BookingSeatRepository;
import com.cinema.booking.booking.validator.OrphanSeatValidator;
import com.cinema.booking.catalog.entity.Seat;
import com.cinema.booking.catalog.entity.Showtime;
import com.cinema.booking.catalog.enums.ShowtimeStatus;
import com.cinema.booking.catalog.repository.SeatRepository;
import com.cinema.booking.catalog.repository.ShowtimeRepository;
import com.cinema.booking.catalog.service.ShowtimeService;
import com.cinema.booking.common.exception.BusinessException;
import com.cinema.booking.common.exception.ErrorCode;
import com.cinema.booking.config.BusinessProperties;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class HoldService {

    private final ShowtimeRepository showtimeRepository;
    private final SeatRepository seatRepository;
    private final BookingSeatRepository bookingSeatRepository;
    private final OrphanSeatValidator orphanSeatValidator;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final BusinessProperties properties;
    private final Clock clock;

    @Transactional(readOnly = true)
    public HoldResponse createHold(Long userId, Long showtimeId, CreateHoldRequest request) {
        Instant now = Instant.now(clock);
        Showtime showtime = showtimeRepository
                .findById(showtimeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Không tìm thấy suất chiếu"));

        Instant closeCutoff = showtime.getStartTime()
                .minus(properties.getBusiness().getBookingCloseBeforeMinutes(), ChronoUnit.MINUTES);
        if (showtime.getStatus() != ShowtimeStatus.SCHEDULED || !now.isBefore(closeCutoff)) {
            throw new BusinessException(ErrorCode.SHOWTIME_CLOSED);
        }

        List<Long> uniqueSortedSeatIds = request.seatIds().stream()
                .distinct()
                .sorted()
                .toList();

        if (uniqueSortedSeatIds.isEmpty()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Danh sách ghế không được để trống");
        }
        if (uniqueSortedSeatIds.size() > properties.getBusiness().getMaxSeatsPerHold()) {
            throw new BusinessException(ErrorCode.TOO_MANY_SEATS);
        }

        List<Seat> allScreenSeats =
                seatRepository.findByScreenIdOrderByRowLabelAscColNumberAsc(showtime.getScreen().getId());
        Map<Long, Seat> seatMap = allScreenSeats.stream().collect(Collectors.toMap(Seat::getId, s -> s));

        for (Long seatId : uniqueSortedSeatIds) {
            Seat seat = seatMap.get(seatId);
            if (seat == null || !seat.isActive()) {
                throw new BusinessException(
                        ErrorCode.VALIDATION_ERROR, "Ghế không thuộc phòng chiếu hoặc đang không khả dụng: " + seatId);
            }
        }

        // BR-BKG-04: Release user's previous hold on this showtime before creating a new one
        releaseExistingUserHoldForShowtime(userId, showtimeId);

        // Build set of already occupied seats (DB active booking_seats + Redis holds by other users)
        Set<Long> dbOccupied = bookingSeatRepository.findByShowtimeIdAndActiveTrue(showtimeId).stream()
                .map(bs -> bs.getSeat().getId())
                .collect(Collectors.toSet());

        List<Long> conflictSeatIds = new ArrayList<>();
        Set<Long> allOccupied = new HashSet<>(dbOccupied);
        for (Seat seat : allScreenSeats) {
            if (!allOccupied.contains(seat.getId())) {
                String owner = redisTemplate.opsForValue().get(ShowtimeService.holdSeatKey(showtimeId, seat.getId()));
                if (owner != null) {
                    allOccupied.add(seat.getId());
                }
            }
        }
        for (Long seatId : uniqueSortedSeatIds) {
            if (allOccupied.contains(seatId)) {
                conflictSeatIds.add(seatId);
            }
        }
        if (!conflictSeatIds.isEmpty()) {
            throw new BusinessException(
                    ErrorCode.SEAT_UNAVAILABLE,
                    "Một hoặc nhiều ghế đã bị giữ hoặc đã bán",
                    Map.of("conflictSeatIds", conflictSeatIds));
        }

        // BR-BKG-10: Orphan seat rule check
        orphanSeatValidator.validate(allScreenSeats, allOccupied, new LinkedHashSet<>(uniqueSortedSeatIds));

        // BR-BKG-03: All-or-Nothing Redis SET NX EX sorted by seat_id ascending
        Duration ttl = Duration.ofMinutes(properties.getBusiness().getHoldTtlMinutes());
        List<String> acquiredKeys = new ArrayList<>();
        List<Long> raceConflicts = new ArrayList<>();

        for (Long seatId : uniqueSortedSeatIds) {
            String key = ShowtimeService.holdSeatKey(showtimeId, seatId);
            Boolean locked = redisTemplate.opsForValue().setIfAbsent(key, String.valueOf(userId), ttl);
            if (Boolean.TRUE.equals(locked)) {
                acquiredKeys.add(key);
            } else {
                raceConflicts.add(seatId);
            }
        }

        if (!raceConflicts.isEmpty()) {
            if (!acquiredKeys.isEmpty()) {
                redisTemplate.delete(acquiredKeys);
            }
            throw new BusinessException(
                    ErrorCode.SEAT_UNAVAILABLE,
                    "Một hoặc nhiều ghế vừa bị người khác giữ",
                    Map.of("conflictSeatIds", raceConflicts));
        }

        String holdId = UUID.randomUUID().toString();
        Instant expiresAt = now.plus(ttl);
        HoldInfo holdInfo = new HoldInfo(holdId, userId, showtimeId, uniqueSortedSeatIds, expiresAt);

        redisTemplate.opsForValue().set(holdInfoKey(holdId), serializeHold(holdInfo), ttl);
        redisTemplate.opsForValue().set(userShowtimeHoldKey(userId, showtimeId), holdId, ttl);
        redisTemplate.opsForSet().add(userHoldsSetKey(userId), holdId);

        return new HoldResponse(holdId, showtimeId, uniqueSortedSeatIds, expiresAt, now);
    }

    public void releaseHold(Long userId, Long showtimeId, String holdId) {
        HoldInfo info = getHoldInfo(holdId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Không tìm thấy phiên giữ ghế"));
        if (!info.userId().equals(userId) || !info.showtimeId().equals(showtimeId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Không tìm thấy phiên giữ ghế");
        }
        deleteHoldResources(info);
    }

    public List<HoldResponse> getMyActiveHolds(Long userId) {
        Instant now = Instant.now(clock);
        Set<String> holdIds = redisTemplate.opsForSet().members(userHoldsSetKey(userId));
        if (holdIds == null || holdIds.isEmpty()) {
            return List.of();
        }
        List<HoldResponse> result = new ArrayList<>();
        for (String holdId : holdIds) {
            Optional<HoldInfo> infoOpt = getHoldInfo(holdId);
            if (infoOpt.isPresent() && infoOpt.get().expiresAt().isAfter(now)) {
                HoldInfo info = infoOpt.get();
                result.add(new HoldResponse(
                        info.holdId(), info.showtimeId(), info.seatIds(), info.expiresAt(), now));
            } else {
                redisTemplate.opsForSet().remove(userHoldsSetKey(userId), holdId);
            }
        }
        return result;
    }

    public Optional<HoldInfo> getHoldInfo(String holdId) {
        String json = redisTemplate.opsForValue().get(holdInfoKey(holdId));
        if (json == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(objectMapper.readValue(json, HoldInfo.class));
        } catch (JsonProcessingException e) {
            return Optional.empty();
        }
    }

    public void deleteHoldResources(HoldInfo info) {
        List<String> keysToDelete = new ArrayList<>();
        for (Long seatId : info.seatIds()) {
            String seatKey = ShowtimeService.holdSeatKey(info.showtimeId(), seatId);
            String owner = redisTemplate.opsForValue().get(seatKey);
            if (String.valueOf(info.userId()).equals(owner)) {
                keysToDelete.add(seatKey);
            }
        }
        keysToDelete.add(holdInfoKey(info.holdId()));
        String currentHoldId = redisTemplate.opsForValue().get(userShowtimeHoldKey(info.userId(), info.showtimeId()));
        if (info.holdId().equals(currentHoldId)) {
            keysToDelete.add(userShowtimeHoldKey(info.userId(), info.showtimeId()));
        }
        redisTemplate.delete(keysToDelete);
        redisTemplate.opsForSet().remove(userHoldsSetKey(info.userId()), info.holdId());
    }

    private void releaseExistingUserHoldForShowtime(Long userId, Long showtimeId) {
        String existingHoldId = redisTemplate.opsForValue().get(userShowtimeHoldKey(userId, showtimeId));
        if (existingHoldId != null) {
            getHoldInfo(existingHoldId).ifPresent(this::deleteHoldResources);
        }
    }

    private String serializeHold(HoldInfo info) {
        try {
            return objectMapper.writeValueAsString(info);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize HoldInfo", e);
        }
    }

    private static String holdInfoKey(String holdId) {
        return "holdinfo:" + holdId;
    }

    private static String userShowtimeHoldKey(Long userId, Long showtimeId) {
        return "userhold:" + userId + ":" + showtimeId;
    }

    private static String userHoldsSetKey(Long userId) {
        return "userholds:" + userId;
    }

    public record HoldInfo(
            String holdId,
            Long userId,
            Long showtimeId,
            List<Long> seatIds,
            Instant expiresAt
    ) {
    }
}
