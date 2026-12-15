package com.cinema.booking.ticket.service;

import com.cinema.booking.ticket.entity.CheckInLog;
import com.cinema.booking.ticket.entity.Ticket;
import com.cinema.booking.ticket.enums.CheckInResult;
import com.cinema.booking.ticket.repository.CheckInLogRepository;
import com.cinema.booking.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CheckInLogWriter {

    private final CheckInLogRepository checkInLogRepository;
    private final UserRepository userRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void write(Ticket ticket, String ticketCode, Long staffId, CheckInResult result, String reason) {
        CheckInLog log = CheckInLog.builder()
                .ticket(ticket)
                .ticketCode(ticketCode)
                .staff(userRepository.getReferenceById(staffId))
                .result(result)
                .reason(reason)
                .build();
        checkInLogRepository.save(log);
    }
}
