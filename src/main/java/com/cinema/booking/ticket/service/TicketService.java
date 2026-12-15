package com.cinema.booking.ticket.service;

import com.cinema.booking.booking.entity.Booking;
import com.cinema.booking.booking.entity.BookingSeat;
import com.cinema.booking.booking.repository.BookingSeatRepository;
import com.cinema.booking.common.exception.BusinessException;
import com.cinema.booking.common.exception.ErrorCode;
import com.cinema.booking.ticket.dto.TicketResponse;
import com.cinema.booking.ticket.entity.Ticket;
import com.cinema.booking.ticket.enums.TicketStatus;
import com.cinema.booking.ticket.mapper.TicketMapper;
import com.cinema.booking.ticket.repository.TicketRepository;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TicketService {

    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int CODE_LENGTH = 8;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final TicketRepository ticketRepository;
    private final BookingSeatRepository bookingSeatRepository;
    private final QrCodeGenerator qrCodeGenerator;
    private final TicketMapper ticketMapper;

    @Transactional
    public List<Ticket> issueTicketsForBooking(Booking booking) {
        List<Ticket> existing = ticketRepository.findByBookingId(booking.getId());
        if (!existing.isEmpty()) {
            return existing;
        }

        List<BookingSeat> bookingSeats = bookingSeatRepository.findByBookingId(booking.getId());
        List<Ticket> created = new ArrayList<>(bookingSeats.size());
        for (BookingSeat bs : bookingSeats) {
            String code = generateUniqueCode();
            String qrPayload = qrCodeGenerator.buildSignedPayload(code);
            created.add(Ticket.builder()
                    .booking(booking)
                    .bookingSeat(bs)
                    .showtime(booking.getShowtime())
                    .seat(bs.getSeat())
                    .ticketCode(code)
                    .qrPayload(qrPayload)
                    .status(TicketStatus.VALID)
                    .build());
        }
        return ticketRepository.saveAll(created);
    }

    @Transactional(readOnly = true)
    public TicketResponse getMyTicket(Long userId, String ticketCode) {
        Ticket ticket = ticketRepository
                .findByTicketCodeAndBookingUserId(ticketCode, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Không tìm thấy vé"));
        return ticketMapper.toResponse(ticket);
    }

    @Transactional(readOnly = true)
    public byte[] getMyTicketQrPng(Long userId, String ticketCode) {
        Ticket ticket = ticketRepository
                .findByTicketCodeAndBookingUserId(ticketCode, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Không tìm thấy vé"));
        return qrCodeGenerator.generatePng(ticket.getQrPayload());
    }

    @Transactional(readOnly = true)
    public Page<TicketResponse> listMyTickets(Long userId, Pageable pageable) {
        return ticketRepository.findByUserIdOrderByShowtimeAsc(userId, pageable).map(ticketMapper::toResponse);
    }

    private String generateUniqueCode() {
        for (int attempt = 0; attempt < 20; attempt++) {
            StringBuilder sb = new StringBuilder(CODE_LENGTH);
            for (int i = 0; i < CODE_LENGTH; i++) {
                sb.append(CODE_ALPHABET.charAt(RANDOM.nextInt(CODE_ALPHABET.length())));
            }
            String candidate = sb.toString();
            if (ticketRepository.findByTicketCode(candidate).isEmpty()) {
                return candidate;
            }
        }
        throw new IllegalStateException("Unable to generate unique ticket code");
    }
}
