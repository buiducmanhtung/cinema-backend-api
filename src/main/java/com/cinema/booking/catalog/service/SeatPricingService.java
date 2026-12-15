package com.cinema.booking.catalog.service;

import com.cinema.booking.catalog.enums.SeatType;
import com.cinema.booking.config.BusinessProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class SeatPricingService {

    private static final long ROUNDING_UNIT = 1_000L;

    private final BusinessProperties properties;

    /**
     * BR-BKG-07: Unit seat price = round up to nearest 1,000 VND of (basePrice * seatMultiplier).
     */
    public long calculateSeatPrice(long basePrice, SeatType seatType) {
        double multiplier = switch (seatType) {
            case STANDARD -> properties.getBusiness().getSeatMultipliers().getStandard();
            case VIP -> properties.getBusiness().getSeatMultipliers().getVip();
            case COUPLE -> properties.getBusiness().getSeatMultipliers().getCouple();
        };
        double raw = basePrice * multiplier;
        return (long) (Math.ceil(raw / ROUNDING_UNIT) * ROUNDING_UNIT);
    }
}
