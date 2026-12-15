package com.cinema.booking.ticket.controller;

import com.cinema.booking.auth.security.UserPrincipal;
import com.cinema.booking.common.dto.ApiResponse;
import com.cinema.booking.ticket.dto.CheckInRequest;
import com.cinema.booking.ticket.dto.CheckInResponse;
import com.cinema.booking.ticket.dto.TicketResponse;
import com.cinema.booking.ticket.service.CheckInService;
import com.cinema.booking.ticket.service.TicketService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/tickets")
@RequiredArgsConstructor
@Tag(name = "Tickets & Check-in", description = "Xem chi tiết vé, ảnh QR và soát vé check-in")
public class TicketController {

    private final TicketService ticketService;
    private final CheckInService checkInService;

    @GetMapping("/{code}")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Xem chi tiết vé của tôi theo mã vé")
    public ResponseEntity<ApiResponse<TicketResponse>> getTicket(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String code) {
        return ResponseEntity.ok(ApiResponse.of(ticketService.getMyTicket(principal.getId(), code)));
    }

    @GetMapping(value = "/{code}/qr", produces = MediaType.IMAGE_PNG_VALUE)
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Tải ảnh PNG mã QR của vé")
    public ResponseEntity<byte[]> getTicketQr(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String code) {
        byte[] qrPng = ticketService.getMyTicketQrPng(principal.getId(), code);
        return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).body(qrPng);
    }

    @PostMapping("/{code}/check-in")
    @PreAuthorize("hasAnyRole('STAFF', 'ADMIN')")
    @Operation(summary = "Soát vé check-in tại rạp (STAFF/ADMIN)")
    public ResponseEntity<ApiResponse<CheckInResponse>> checkIn(
            @AuthenticationPrincipal UserPrincipal staff,
            @PathVariable String code,
            @RequestBody(required = false) CheckInRequest request) {
        return ResponseEntity.ok(ApiResponse.of(checkInService.checkIn(staff, code, request)));
    }
}
