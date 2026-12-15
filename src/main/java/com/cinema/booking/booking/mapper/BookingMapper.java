package com.cinema.booking.booking.mapper;

import com.cinema.booking.booking.dto.BookingResponse;
import com.cinema.booking.booking.dto.BookingSeatResponse;
import com.cinema.booking.booking.entity.Booking;
import com.cinema.booking.booking.entity.BookingSeat;
import com.cinema.booking.payment.dto.RefundResponse;
import com.cinema.booking.ticket.dto.TicketResponse;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class BookingMapper {

    public BookingResponse toResponse(
            Booking booking,
            List<BookingSeat> bookingSeats,
            List<TicketResponse> tickets,
            List<RefundResponse> refunds) {
        List<BookingSeatResponse> seatResponses = bookingSeats.stream()
                .map(bs -> new BookingSeatResponse(
                        bs.getSeat().getId(),
                        bs.getSeat().getSeatCode(),
                        bs.getSeat().getSeatType(),
                        bs.getUnitPrice()))
                .toList();

        return new BookingResponse(
                booking.getId(),
                booking.getBookingCode(),
                booking.getStatus(),
                booking.getShowtime().getId(),
                booking.getShowtime().getMovie().getTitle(),
                booking.getShowtime().getScreen().getCinema().getName(),
                booking.getShowtime().getScreen().getName(),
                booking.getShowtime().getStartTime(),
                booking.getSubtotalAmount(),
                booking.getDiscountAmount(),
                booking.getTotalAmount(),
                booking.getPromotion() != null ? booking.getPromotion().getCode() : null,
                booking.getExpiresAt(),
                booking.getPaidAt(),
                booking.getCancelledAt(),
                booking.getCancellationReason(),
                seatResponses,
                tickets != null ? tickets : List.of(),
                refunds != null ? refunds : List.of(),
                booking.getCreatedAt());
    }
}
