package com.cinema.booking.booking.dto;

import com.cinema.booking.booking.enums.BookingStatus;
import com.cinema.booking.payment.dto.RefundResponse;

public record CancelBookingResponse(
        Long bookingId,
        String bookingCode,
        BookingStatus bookingStatus,
        RefundResponse refund,
        String message
) {
}
