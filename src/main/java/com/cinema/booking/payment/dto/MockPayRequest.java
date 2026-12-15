package com.cinema.booking.payment.dto;

import com.cinema.booking.payment.enums.MockScenario;
import jakarta.validation.constraints.NotBlank;

public record MockPayRequest(
        @NotBlank String txnRef,
        MockScenario simulateScenario
) {
}
