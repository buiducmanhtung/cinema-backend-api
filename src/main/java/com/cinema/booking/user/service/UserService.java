package com.cinema.booking.user.service;

import com.cinema.booking.auth.repository.RefreshTokenRepository;
import com.cinema.booking.catalog.entity.Cinema;
import com.cinema.booking.catalog.repository.CinemaRepository;
import com.cinema.booking.common.exception.BusinessException;
import com.cinema.booking.common.exception.ErrorCode;
import com.cinema.booking.report.service.AuditLogService;
import com.cinema.booking.user.dto.ChangePasswordRequest;
import com.cinema.booking.user.dto.CreateStaffRequest;
import com.cinema.booking.user.dto.UpdateProfileRequest;
import com.cinema.booking.user.dto.UpdateUserStatusRequest;
import com.cinema.booking.user.dto.UserProfileResponse;
import com.cinema.booking.user.entity.User;
import com.cinema.booking.user.enums.UserRole;
import com.cinema.booking.user.enums.UserStatus;
import com.cinema.booking.user.mapper.UserMapper;
import com.cinema.booking.user.repository.UserRepository;
import java.time.Clock;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final CinemaRepository cinemaRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;
    private final AuditLogService auditLogService;
    private final Clock clock;

    @Transactional(readOnly = true)
    public UserProfileResponse getProfile(Long userId) {
        User user = userRepository
                .findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        return userMapper.toProfileResponse(user);
    }

    @Transactional
    public UserProfileResponse updateProfile(Long userId, UpdateProfileRequest request) {
        User user = userRepository
                .findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        user.setFullName(request.fullName().trim());
        user.setPhone(request.phone() != null ? request.phone().trim() : null);
        return userMapper.toProfileResponse(userRepository.save(user));
    }

    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest request) {
        User user = userRepository
                .findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Mật khẩu hiện tại không đúng");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
        refreshTokenRepository.revokeAllByUserId(userId, Instant.now(clock));
    }

    @Transactional
    public UserProfileResponse createStaff(Long adminId, CreateStaffRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new BusinessException(ErrorCode.EMAIL_ALREADY_EXISTS);
        }
        Cinema cinema = cinemaRepository
                .findById(request.cinemaId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Không tìm thấy rạp chiếu"));

        User staff = User.builder()
                .email(normalizedEmail)
                .passwordHash(passwordEncoder.encode(request.password()))
                .fullName(request.fullName().trim())
                .phone(request.phone() != null ? request.phone().trim() : null)
                .role(UserRole.STAFF)
                .status(UserStatus.ACTIVE)
                .cinema(cinema)
                .consentAt(Instant.now(clock))
                .build();
        User saved = userRepository.save(staff);
        auditLogService.record(
                adminId, "CREATE_STAFF", "USER", String.valueOf(saved.getId()), "cinemaId=" + cinema.getId());
        return userMapper.toProfileResponse(saved);
    }

    @Transactional
    public UserProfileResponse updateUserStatus(Long adminId, Long targetUserId, UpdateUserStatusRequest request) {
        if (adminId.equals(targetUserId)) {
            throw new BusinessException(ErrorCode.CONFLICT, "Admin không thể tự khóa hoặc đổi trạng thái chính mình");
        }
        User user = userRepository
                .findById(targetUserId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        user.setStatus(request.status());
        User saved = userRepository.save(user);
        if (request.status() == UserStatus.LOCKED) {
            refreshTokenRepository.revokeAllByUserId(targetUserId, Instant.now(clock));
        }
        auditLogService.record(
                adminId,
                "UPDATE_USER_STATUS",
                "USER",
                String.valueOf(targetUserId),
                "status=" + request.status() + ",reason=" + request.reason());
        return userMapper.toProfileResponse(saved);
    }

    @Transactional(readOnly = true)
    public Page<UserProfileResponse> listUsers(
            UserRole role, UserStatus status, String keyword, Pageable pageable) {
        return userRepository
                .searchUsers(role, status, keyword, pageable)
                .map(userMapper::toProfileResponse);
    }
}
