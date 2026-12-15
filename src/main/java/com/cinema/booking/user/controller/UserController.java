package com.cinema.booking.user.controller;

import com.cinema.booking.auth.security.UserPrincipal;
import com.cinema.booking.booking.dto.BookingResponse;
import com.cinema.booking.booking.dto.HoldResponse;
import com.cinema.booking.booking.enums.BookingStatus;
import com.cinema.booking.booking.service.BookingService;
import com.cinema.booking.booking.service.HoldService;
import com.cinema.booking.common.dto.ApiResponse;
import com.cinema.booking.common.util.PaginationUtil;
import com.cinema.booking.ticket.dto.TicketResponse;
import com.cinema.booking.ticket.service.TicketService;
import com.cinema.booking.user.dto.ChangePasswordRequest;
import com.cinema.booking.user.dto.UpdateProfileRequest;
import com.cinema.booking.user.dto.UserProfileResponse;
import com.cinema.booking.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users/me")
@RequiredArgsConstructor
@Tag(name = "User", description = "Hồ sơ cá nhân, đổi mật khẩu, hold, đơn và vé của tôi")
public class UserController {

    private final UserService userService;
    private final HoldService holdService;
    private final BookingService bookingService;
    private final TicketService ticketService;

    @GetMapping
    @Operation(summary = "Xem hồ sơ cá nhân")
    public ResponseEntity<ApiResponse<UserProfileResponse>> getProfile(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.of(userService.getProfile(principal.getId())));
    }

    @PatchMapping
    @Operation(summary = "Cập nhật họ tên và số điện thoại")
    public ResponseEntity<ApiResponse<UserProfileResponse>> updateProfile(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody UpdateProfileRequest request) {
        return ResponseEntity.ok(ApiResponse.of(userService.updateProfile(principal.getId(), request)));
    }

    @PatchMapping("/password")
    @Operation(summary = "Đổi mật khẩu")
    public ResponseEntity<Void> changePassword(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody ChangePasswordRequest request) {
        userService.changePassword(principal.getId(), request);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/holds")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Xem các phiên giữ ghế đang hoạt động của tôi")
    public ResponseEntity<ApiResponse<List<HoldResponse>>> getMyHolds(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.of(holdService.getMyActiveHolds(principal.getId())));
    }

    @GetMapping("/bookings")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Xem lịch sử đơn đặt vé của tôi (phân trang)")
    public ResponseEntity<ApiResponse<List<BookingResponse>>> getMyBookings(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) BookingStatus status,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer limit) {
        Page<BookingResponse> result = bookingService.listMyBookings(
                principal.getId(), status, PaginationUtil.toPageable(page, limit));
        return ResponseEntity.ok(ApiResponse.of(result.getContent(), PaginationUtil.toMeta(result)));
    }

    @GetMapping("/tickets")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Xem danh sách vé của tôi (vé sắp chiếu lên trước)")
    public ResponseEntity<ApiResponse<List<TicketResponse>>> getMyTickets(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer limit) {
        Page<TicketResponse> result =
                ticketService.listMyTickets(principal.getId(), PaginationUtil.toPageable(page, limit));
        return ResponseEntity.ok(ApiResponse.of(result.getContent(), PaginationUtil.toMeta(result)));
    }
}
