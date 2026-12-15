package com.cinema.booking.ticket.controller;

import com.cinema.booking.auth.security.UserPrincipal;
import com.cinema.booking.common.dto.ApiResponse;
import com.cinema.booking.common.util.PaginationUtil;
import com.cinema.booking.ticket.dto.StaffBookingLookupResponse;
import com.cinema.booking.ticket.service.CheckInService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/staff/bookings")
@PreAuthorize("hasAnyRole('STAFF', 'ADMIN')")
@RequiredArgsConstructor
@Tag(name = "Staff - Bookings", description = "Tra cứu đơn đặt vé hỗ trợ khách hàng tại quầy")
public class StaffBookingController {

    private final CheckInService checkInService;

    @GetMapping
    @Operation(summary = "Tra cứu đơn đặt vé theo mã đơn, email hoặc số điện thoại (dữ liệu nhạy cảm được che)")
    public ResponseEntity<ApiResponse<List<StaffBookingLookupResponse>>> lookupBookings(
            @AuthenticationPrincipal UserPrincipal staff,
            @RequestParam(required = false) String code,
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String phone,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer limit) {
        Page<StaffBookingLookupResponse> result =
                checkInService.lookupBookings(staff, code, email, phone, PaginationUtil.toPageable(page, limit));
        return ResponseEntity.ok(ApiResponse.of(result.getContent(), PaginationUtil.toMeta(result)));
    }
}
