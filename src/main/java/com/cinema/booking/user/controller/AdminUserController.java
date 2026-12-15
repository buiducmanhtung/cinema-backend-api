package com.cinema.booking.user.controller;

import com.cinema.booking.auth.security.UserPrincipal;
import com.cinema.booking.common.dto.ApiResponse;
import com.cinema.booking.common.util.PaginationUtil;
import com.cinema.booking.user.dto.CreateStaffRequest;
import com.cinema.booking.user.dto.UpdateUserStatusRequest;
import com.cinema.booking.user.dto.UserProfileResponse;
import com.cinema.booking.user.enums.UserRole;
import com.cinema.booking.user.enums.UserStatus;
import com.cinema.booking.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Tag(name = "Admin - Users", description = "Quản lý tài khoản nhân viên và người dùng")
public class AdminUserController {

    private final UserService userService;

    @PostMapping("/staff")
    @Operation(summary = "Tạo tài khoản nhân viên (STAFF) gắn rạp")
    public ResponseEntity<ApiResponse<UserProfileResponse>> createStaff(
            @AuthenticationPrincipal UserPrincipal admin,
            @Valid @RequestBody CreateStaffRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.of(userService.createStaff(admin.getId(), request)));
    }

    @GetMapping("/users")
    @Operation(summary = "Danh sách người dùng có lọc theo vai trò, trạng thái, từ khóa")
    public ResponseEntity<ApiResponse<List<UserProfileResponse>>> listUsers(
            @RequestParam(required = false) UserRole role,
            @RequestParam(required = false) UserStatus status,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer limit) {
        Page<UserProfileResponse> result = userService.listUsers(
                role, status, q, PaginationUtil.toPageable(page, limit, Sort.by(Sort.Direction.DESC, "createdAt")));
        return ResponseEntity.ok(ApiResponse.of(result.getContent(), PaginationUtil.toMeta(result)));
    }

    @PatchMapping("/users/{id}/status")
    @Operation(summary = "Khóa hoặc mở khóa tài khoản người dùng")
    public ResponseEntity<ApiResponse<UserProfileResponse>> updateStatus(
            @AuthenticationPrincipal UserPrincipal admin,
            @PathVariable Long id,
            @Valid @RequestBody UpdateUserStatusRequest request) {
        return ResponseEntity.ok(ApiResponse.of(userService.updateUserStatus(admin.getId(), id, request)));
    }
}
