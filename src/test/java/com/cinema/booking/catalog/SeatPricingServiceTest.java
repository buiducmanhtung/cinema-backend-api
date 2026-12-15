package com.cinema.booking.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import com.cinema.booking.catalog.enums.SeatType;
import com.cinema.booking.catalog.service.SeatPricingService;
import com.cinema.booking.config.BusinessProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SeatPricingServiceTest {

    private SeatPricingService seatPricingService;

    @BeforeEach
    void setUp() {
        BusinessProperties properties = new BusinessProperties();
        seatPricingService = new SeatPricingService(properties);
    }

    @Test
    void shouldCalculateStandardSeatPriceWithMultiplier1() {
        assertThat(seatPricingService.calculateSeatPrice(85_000L, SeatType.STANDARD))
                .isEqualTo(85_000L);
        assertThat(seatPricingService.calculateSeatPrice(100_000L, SeatType.STANDARD))
                .isEqualTo(100_000L);
    }

    @Test
    void shouldCalculateVipSeatPriceWithMultiplier125AndCeilingRoundingTo1000() {
        // 85,000 * 1.25 = 106,250 -> ceiling to nearest 1,000 = 107,000
        assertThat(seatPricingService.calculateSeatPrice(85_000L, SeatType.VIP))
                .isEqualTo(107_000L);

        // 95,000 * 1.25 = 118,750 -> ceiling to nearest 1,000 = 119,000
        assertThat(seatPricingService.calculateSeatPrice(95_000L, SeatType.VIP))
                .isEqualTo(119_000L);

        // 120,000 * 1.25 = 150,000 -> exact multiple of 1,000 = 150,000
        assertThat(seatPricingService.calculateSeatPrice(120_000L, SeatType.VIP))
                .isEqualTo(150_000L);
    }

    @Test
    void shouldCalculateCoupleSeatPriceWithMultiplier2() {
        assertThat(seatPricingService.calculateSeatPrice(85_000L, SeatType.COUPLE))
                .isEqualTo(170_000L);
        assertThat(seatPricingService.calculateSeatPrice(120_000L, SeatType.COUPLE))
                .isEqualTo(240_000L);
    }
}
