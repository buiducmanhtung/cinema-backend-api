package com.cinema.booking.payment.dto;

import jakarta.validation.constraints.NotBlank;

public record ManualRefundRequest(
        @NotBlank(message = "Lý do hoàn tiền thủ công không được để trống")
        String reason
) {
}
