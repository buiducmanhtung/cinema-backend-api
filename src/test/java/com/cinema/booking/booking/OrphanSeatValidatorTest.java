package com.cinema.booking.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cinema.booking.booking.validator.OrphanSeatValidator;
import com.cinema.booking.catalog.entity.Seat;
import com.cinema.booking.catalog.enums.SeatType;
import com.cinema.booking.common.exception.BusinessException;
import com.cinema.booking.common.exception.ErrorCode;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class OrphanSeatValidatorTest {

    private OrphanSeatValidator validator;
    private List<Seat> rowASeats;
    private List<Seat> rowHCoupleSeats;

    @BeforeEach
    void setUp() {
        validator = new OrphanSeatValidator();
        rowASeats = buildRow("A", 1L, 10, SeatType.STANDARD);
        rowHCoupleSeats = buildRow("H", 101L, 10, SeatType.COUPLE);
    }

    @Test
    void shouldThrowWhenLeavingSingleEmptySeatAgainstLeftWall() {
        // Selecting A2 when A1 is free leaves A1 orphaned against the left wall
        assertThatThrownBy(() -> validator.validate(rowASeats, Set.of(), Set.of(2L)))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException be = (BusinessException) ex;
                    assertThat(be.getErrorCode()).isEqualTo(ErrorCode.ORPHAN_SEAT_NOT_ALLOWED);
                    assertThat(be.getDetails()).hasSize(1);
                    assertThat(be.getDetails().get(0).get("orphanSeatCodes"))
                            .isEqualTo(List.of("A1"));
                });
    }

    @Test
    void shouldThrowWhenLeavingSingleEmptySeatAgainstRightWall() {
        // Selecting A9 when A10 is free leaves A10 orphaned against the right wall
        assertThatThrownBy(() -> validator.validate(rowASeats, Set.of(), Set.of(9L)))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException be = (BusinessException) ex;
                    assertThat(be.getErrorCode()).isEqualTo(ErrorCode.ORPHAN_SEAT_NOT_ALLOWED);
                    assertThat(be.getDetails()).hasSize(1);
                    assertThat(be.getDetails().get(0).get("orphanSeatCodes"))
                            .isEqualTo(List.of("A10"));
                });
    }

    @Test
    void shouldThrowWhenLeavingSingleEmptySeatBetweenOccupiedAndSelected() {
        // A1 is already occupied; selecting A3 leaves A2 orphaned between A1 and A3
        assertThatThrownBy(() -> validator.validate(rowASeats, Set.of(1L), Set.of(3L)))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException be = (BusinessException) ex;
                    assertThat(be.getErrorCode()).isEqualTo(ErrorCode.ORPHAN_SEAT_NOT_ALLOWED);
                    assertThat(be.getDetails()).hasSize(1);
                    assertThat(be.getDetails().get(0).get("orphanSeatCodes"))
                            .isEqualTo(List.of("A2"));
                });
    }

    @Test
    void shouldPassForValidContiguousSelections() {
        // Selecting A1 and A2 against left wall -> valid
        assertThatCode(() -> validator.validate(rowASeats, Set.of(), Set.of(1L, 2L)))
                .doesNotThrowAnyException();

        // A1 occupied; selecting A2 and A3 contiguously -> valid
        assertThatCode(() -> validator.validate(rowASeats, Set.of(1L), Set.of(2L, 3L)))
                .doesNotThrowAnyException();
    }

    @Test
    void shouldExemptCoupleSeatsFromOrphanRule() {
        // Selecting H2 (COUPLE) when H1 is free -> exempt, should pass
        assertThatCode(() -> validator.validate(rowHCoupleSeats, Set.of(), Set.of(102L)))
                .doesNotThrowAnyException();
    }

    @Test
    void shouldPassWhenPreExistingOrphanSeatIsUntouched() {
        // A1 is already orphaned because A2 was previously occupied.
        // Selecting A5 and A6 does not create any new orphan seat.
        assertThatCode(() -> validator.validate(rowASeats, Set.of(2L), Set.of(5L, 6L)))
                .doesNotThrowAnyException();
    }

    private List<Seat> buildRow(String rowLabel, long startId, int cols, SeatType seatType) {
        List<Seat> seats = new ArrayList<>(cols);
        for (int col = 1; col <= cols; col++) {
            seats.add(Seat.builder()
                    .id(startId + col - 1)
                    .rowLabel(rowLabel)
                    .colNumber(col)
                    .seatCode(rowLabel + col)
                    .seatType(seatType)
                    .active(true)
                    .build());
        }
        return seats;
    }
}
