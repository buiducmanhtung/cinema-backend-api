package com.cinema.booking.booking.validator;

import com.cinema.booking.catalog.entity.Seat;
import com.cinema.booking.catalog.enums.SeatType;
import com.cinema.booking.common.exception.BusinessException;
import com.cinema.booking.common.exception.ErrorCode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class OrphanSeatValidator {

    /**
     * BR-BKG-10 & SRS Section 12.5:
     * Rejects selections that create a single AVAILABLE single-seat (STANDARD/VIP) trapped between
     * two occupied/unavailable seats or between an occupied seat and a wall/aisle.
     * Skips COUPLE seats and ignores orphans that already existed prior to this selection.
     */
    public void validate(List<Seat> allScreenSeats, Set<Long> alreadyOccupiedSeatIds, Set<Long> selectedSeatIds) {
        Set<String> touchedRows = allScreenSeats.stream()
                .filter(s -> selectedSeatIds.contains(s.getId()) && s.getSeatType() != SeatType.COUPLE)
                .map(Seat::getRowLabel)
                .collect(Collectors.toSet());

        if (touchedRows.isEmpty()) {
            return;
        }

        Map<String, List<Seat>> seatsByRow = allScreenSeats.stream()
                .filter(s -> touchedRows.contains(s.getRowLabel()))
                .collect(Collectors.groupingBy(Seat::getRowLabel));

        Set<String> orphanSeatCodes = new LinkedHashSet<>();

        for (String row : touchedRows) {
            List<Seat> rowSeats = seatsByRow.getOrDefault(row, List.of()).stream()
                    .sorted(Comparator.comparingInt(Seat::getColNumber))
                    .toList();
            int n = rowSeats.size();
            boolean[] before = new boolean[n];
            boolean[] after = new boolean[n];

            for (int i = 0; i < n; i++) {
                Seat seat = rowSeats.get(i);
                boolean isUnavailableOrCouple = !seat.isActive() || seat.getSeatType() == SeatType.COUPLE;
                boolean isAlreadyTaken = alreadyOccupiedSeatIds.contains(seat.getId());
                before[i] = isUnavailableOrCouple || isAlreadyTaken;
                after[i] = before[i] || selectedSeatIds.contains(seat.getId());
            }

            for (int i = 0; i < n; i++) {
                if (after[i]) {
                    continue;
                }
                boolean afterLeft = (i == 0) || after[i - 1];
                boolean afterRight = (i == n - 1) || after[i + 1];
                if (afterLeft && afterRight) {
                    boolean beforeLeft = (i == 0) || before[i - 1];
                    boolean beforeRight = (i == n - 1) || before[i + 1];
                    if (!(beforeLeft && beforeRight)) {
                        orphanSeatCodes.add(rowSeats.get(i).getSeatCode());
                    }
                }
            }
        }

        if (!orphanSeatCodes.isEmpty()) {
            throw new BusinessException(
                    ErrorCode.ORPHAN_SEAT_NOT_ALLOWED,
                    "Không được để trống 1 ghế lẻ trên cùng hàng.",
                    List.of(Map.of(
                            "field", "seatIds",
                            "orphanSeatCodes", new ArrayList<>(orphanSeatCodes))));
        }
    }
}
