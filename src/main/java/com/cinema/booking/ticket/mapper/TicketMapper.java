package com.cinema.booking.ticket.mapper;

import com.cinema.booking.ticket.dto.CheckInLogResponse;
import com.cinema.booking.ticket.dto.TicketResponse;
import com.cinema.booking.ticket.entity.CheckInLog;
import com.cinema.booking.ticket.entity.Ticket;
import org.springframework.stereotype.Component;

@Component
public class TicketMapper {

    public TicketResponse toResponse(Ticket ticket) {
        return new TicketResponse(
                ticket.getId(),
                ticket.getTicketCode(),
                ticket.getQrPayload(),
                ticket.getStatus(),
                ticket.getBooking().getId(),
                ticket.getBooking().getBookingCode(),
                ticket.getShowtime().getId(),
                ticket.getShowtime().getMovie().getTitle(),
                ticket.getShowtime().getScreen().getCinema().getName(),
                ticket.getShowtime().getScreen().getName(),
                ticket.getShowtime().getStartTime(),
                ticket.getSeat().getSeatCode(),
                ticket.getSeat().getSeatType(),
                ticket.getCheckedInAt());
    }

    public CheckInLogResponse toLogResponse(CheckInLog log) {
        return new CheckInLogResponse(
                log.getId(),
                log.getTicket() != null ? log.getTicket().getId() : null,
                log.getTicketCode(),
                log.getStaff().getId(),
                log.getStaff().getEmail(),
                log.getResult(),
                log.getReason(),
                log.getCreatedAt());
    }
}
