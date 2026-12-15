package com.cinema.booking.ticket.repository;

import com.cinema.booking.ticket.entity.CheckInLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CheckInLogRepository extends JpaRepository<CheckInLog, Long> {

    Page<CheckInLog> findAllByOrderByCreatedAtDesc(Pageable pageable);

    Page<CheckInLog> findByTicketIdOrderByCreatedAtDesc(Long ticketId, Pageable pageable);
}
