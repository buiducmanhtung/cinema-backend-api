package com.cinema.booking.ticket.dto;

import com.cinema.booking.booking.enums.BookingStatus;
import java.time.Instant;
import java.util.List;

public record StaffBookingLookupResponse(
        Long bookingId,
        String bookingCode,
        BookingStatus status,
        String maskedEmail,
        String maskedPhone,
        String movieTitle,
        String screenName,
        Instant startTime,
        long totalAmount,
        List<String> seatCodes,
        List<String> ticketCodes
) {
}
