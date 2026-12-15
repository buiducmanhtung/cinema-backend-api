package com.cinema.booking.ticket.service;

import com.cinema.booking.auth.security.UserPrincipal;
import com.cinema.booking.booking.entity.Booking;
import com.cinema.booking.booking.enums.BookingStatus;
import com.cinema.booking.booking.repository.BookingRepository;
import com.cinema.booking.booking.repository.BookingSeatRepository;
import com.cinema.booking.common.exception.BusinessException;
import com.cinema.booking.common.exception.ErrorCode;
import com.cinema.booking.common.util.MaskingUtil;
import com.cinema.booking.config.BusinessProperties;
import com.cinema.booking.ticket.dto.CheckInLogResponse;
import com.cinema.booking.ticket.dto.CheckInRequest;
import com.cinema.booking.ticket.dto.CheckInResponse;
import com.cinema.booking.ticket.dto.StaffBookingLookupResponse;
import com.cinema.booking.ticket.entity.Ticket;
import com.cinema.booking.ticket.enums.CheckInResult;
import com.cinema.booking.ticket.enums.TicketStatus;
import com.cinema.booking.ticket.mapper.TicketMapper;
import com.cinema.booking.ticket.repository.CheckInLogRepository;
import com.cinema.booking.ticket.repository.TicketRepository;
import com.cinema.booking.user.enums.UserRole;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CheckInService {

    private final TicketRepository ticketRepository;
    private final CheckInLogRepository checkInLogRepository;
    private final CheckInLogWriter checkInLogWriter;
    private final BookingRepository bookingRepository;
    private final BookingSeatRepository bookingSeatRepository;
    private final QrCodeGenerator qrCodeGenerator;
    private final TicketMapper ticketMapper;
    private final BusinessProperties properties;
    private final Clock clock;

    @Transactional
    public CheckInResponse checkIn(UserPrincipal staff, String ticketCode, CheckInRequest request) {
        Instant now = Instant.now(clock);

        if (request != null && request.qrPayload() != null && !request.qrPayload().isBlank()) {
            if (!qrCodeGenerator.verifySignedPayload(ticketCode, request.qrPayload())) {
                checkInLogWriter.write(null, ticketCode, staff.getId(), CheckInResult.REJECTED, "INVALID_TICKET");
                throw new BusinessException(ErrorCode.INVALID_TICKET);
            }
        }

        Ticket ticket = ticketRepository.findByTicketCode(ticketCode).orElse(null);
        if (ticket == null) {
            checkInLogWriter.write(null, ticketCode, staff.getId(), CheckInResult.REJECTED, "INVALID_TICKET");
            throw new BusinessException(ErrorCode.INVALID_TICKET);
        }

        Long showtimeCinemaId = ticket.getShowtime().getScreen().getCinema().getId();
        if (staff.getRole() == UserRole.STAFF
                && (staff.getCinemaId() == null || !staff.getCinemaId().equals(showtimeCinemaId))) {
            checkInLogWriter.write(ticket, ticketCode, staff.getId(), CheckInResult.REJECTED, "WRONG_CINEMA");
            throw new BusinessException(ErrorCode.WRONG_CINEMA);
        }

        if (ticket.getStatus() == TicketStatus.USED) {
            checkInLogWriter.write(ticket, ticketCode, staff.getId(), CheckInResult.REJECTED, "ALREADY_USED");
            throw new BusinessException(
                    ErrorCode.ALREADY_USED,
                    "Vé đã được sử dụng",
                    Map.of("checkedInAt", String.valueOf(ticket.getCheckedInAt())));
        }

        if (ticket.getStatus() == TicketStatus.VOID || ticket.getBooking().getStatus() != BookingStatus.PAID) {
            checkInLogWriter.write(ticket, ticketCode, staff.getId(), CheckInResult.REJECTED, "TICKET_VOID");
            throw new BusinessException(ErrorCode.TICKET_VOID);
        }

        Instant startTime = ticket.getShowtime().getStartTime();
        Instant windowStart =
                startTime.minus(properties.getBusiness().getCheckInBeforeMinutes(), ChronoUnit.MINUTES);
        Instant windowEnd =
                startTime.plus(properties.getBusiness().getCheckInAfterMinutes(), ChronoUnit.MINUTES);
        if (now.isBefore(windowStart) || now.isAfter(windowEnd)) {
            checkInLogWriter.write(ticket, ticketCode, staff.getId(), CheckInResult.REJECTED, "OUT_OF_WINDOW");
            throw new BusinessException(ErrorCode.OUT_OF_WINDOW);
        }

        int updated = ticketRepository.markAsUsedConditionally(ticket.getId(), now, staff.getId());
        if (updated == 0) {
            Ticket refreshed = ticketRepository.findById(ticket.getId()).orElse(ticket);
            checkInLogWriter.write(ticket, ticketCode, staff.getId(), CheckInResult.REJECTED, "ALREADY_USED");
            throw new BusinessException(
                    ErrorCode.ALREADY_USED,
                    "Vé đã được sử dụng",
                    Map.of("checkedInAt", String.valueOf(refreshed.getCheckedInAt())));
        }

        checkInLogWriter.write(ticket, ticketCode, staff.getId(), CheckInResult.SUCCESS, null);
        return new CheckInResponse(
                ticket.getTicketCode(),
                ticket.getShowtime().getMovie().getTitle(),
                ticket.getShowtime().getScreen().getCinema().getName(),
                ticket.getShowtime().getScreen().getName(),
                ticket.getSeat().getSeatCode(),
                startTime,
                now);
    }

    @Transactional(readOnly = true)
    public Page<StaffBookingLookupResponse> lookupBookings(
            UserPrincipal staff, String code, String email, String phone, Pageable pageable) {
        Long cinemaScope = staff.getRole() == UserRole.STAFF ? staff.getCinemaId() : null;
        return bookingRepository
                .searchForStaff(cinemaScope, blankToNull(code), blankToNull(email), blankToNull(phone), pageable)
                .map(this::toStaffLookup);
    }

    @Transactional(readOnly = true)
    public Page<CheckInLogResponse> listCheckInLogs(Long ticketId, Pageable pageable) {
        if (ticketId != null) {
            return checkInLogRepository
                    .findByTicketIdOrderByCreatedAtDesc(ticketId, pageable)
                    .map(ticketMapper::toLogResponse);
        }
        return checkInLogRepository.findAllByOrderByCreatedAtDesc(pageable).map(ticketMapper::toLogResponse);
    }

    private StaffBookingLookupResponse toStaffLookup(Booking booking) {
        List<String> seatCodes = bookingSeatRepository.findByBookingId(booking.getId()).stream()
                .map(bs -> bs.getSeat().getSeatCode())
                .toList();
        List<String> ticketCodes = ticketRepository.findByBookingId(booking.getId()).stream()
                .map(Ticket::getTicketCode)
                .toList();
        return new StaffBookingLookupResponse(
                booking.getId(),
                booking.getBookingCode(),
                booking.getStatus(),
                MaskingUtil.maskEmail(booking.getUser().getEmail()),
                MaskingUtil.maskPhone(booking.getUser().getPhone()),
                booking.getShowtime().getMovie().getTitle(),
                booking.getShowtime().getScreen().getName(),
                booking.getShowtime().getStartTime(),
                booking.getTotalAmount(),
                seatCodes,
                ticketCodes);
    }

    private String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
