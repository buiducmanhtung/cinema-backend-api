package com.cinema.booking.booking.dto;

import com.cinema.booking.booking.enums.BookingStatus;
import com.cinema.booking.payment.dto.RefundResponse;
import com.cinema.booking.ticket.dto.TicketResponse;
import java.time.Instant;
import java.util.List;

public record BookingResponse(
        Long id,
        String bookingCode,
        BookingStatus status,
        Long showtimeId,
        String movieTitle,
        String cinemaName,
        String screenName,
        Instant startTime,
        long subtotalAmount,
        long discountAmount,
        long totalAmount,
        String promotionCode,
        Instant expiresAt,
        Instant paidAt,
        Instant cancelledAt,
        String cancellationReason,
        List<BookingSeatResponse> seats,
        List<TicketResponse> tickets,
        List<RefundResponse> refunds,
        Instant createdAt
) {
}
