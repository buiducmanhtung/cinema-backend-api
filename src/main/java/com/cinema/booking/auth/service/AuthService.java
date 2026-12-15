package com.cinema.booking.auth.service;

import com.cinema.booking.auth.dto.AuthResponse;
import com.cinema.booking.auth.dto.ForgotPasswordRequest;
import com.cinema.booking.auth.dto.LoginRequest;
import com.cinema.booking.auth.dto.RefreshTokenRequest;
import com.cinema.booking.auth.dto.RegisterRequest;
import com.cinema.booking.auth.dto.ResetPasswordRequest;
import com.cinema.booking.auth.entity.PasswordResetToken;
import com.cinema.booking.auth.entity.RefreshToken;
import com.cinema.booking.auth.repository.PasswordResetTokenRepository;
import com.cinema.booking.auth.repository.RefreshTokenRepository;
import com.cinema.booking.auth.security.JwtProvider;
import com.cinema.booking.common.exception.BusinessException;
import com.cinema.booking.common.exception.ErrorCode;
import com.cinema.booking.common.util.HmacUtil;
import com.cinema.booking.config.BusinessProperties;
import com.cinema.booking.notification.service.EmailService;
import com.cinema.booking.user.dto.UserProfileResponse;
import com.cinema.booking.user.entity.User;
import com.cinema.booking.user.enums.UserRole;
import com.cinema.booking.user.enums.UserStatus;
import com.cinema.booking.user.mapper.UserMapper;
import com.cinema.booking.user.repository.UserRepository;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtProvider jwtProvider;
    private final LoginAttemptService loginAttemptService;
    private final EmailService emailService;
    private final UserMapper userMapper;
    private final BusinessProperties properties;
    private final Clock clock;

    @Transactional
    public UserProfileResponse register(RegisterRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new BusinessException(ErrorCode.EMAIL_ALREADY_EXISTS);
        }

        User user = User.builder()
                .email(normalizedEmail)
                .passwordHash(passwordEncoder.encode(request.password()))
                .fullName(request.fullName().trim())
                .phone(request.phone() != null ? request.phone().trim() : null)
                .role(UserRole.CUSTOMER)
                .status(UserStatus.ACTIVE)
                .consentAt(Instant.now(clock))
                .build();

        return userMapper.toProfileResponse(userRepository.save(user));
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        if (loginAttemptService.isLocked(normalizedEmail)) {
            throw new BusinessException(ErrorCode.ACCOUNT_TEMP_LOCKED);
        }

        User user = userRepository.findByEmailIgnoreCase(normalizedEmail).orElse(null);
        if (user == null || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            loginAttemptService.recordFailure(normalizedEmail);
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
        }

        if (user.getStatus() == UserStatus.LOCKED) {
            throw new BusinessException(ErrorCode.ACCOUNT_LOCKED);
        }

        loginAttemptService.clearFailures(normalizedEmail);
        return issueTokenPair(user, UUID.randomUUID().toString());
    }

    @Transactional
    public AuthResponse refresh(RefreshTokenRequest request) {
        Instant now = Instant.now(clock);
        String tokenHash = HmacUtil.sha256Hex(request.refreshToken());
        RefreshToken existing = refreshTokenRepository
                .findByTokenHash(tokenHash)
                .orElseThrow(() -> new BusinessException(ErrorCode.TOKEN_EXPIRED));

        if (existing.isRevoked()) {
            refreshTokenRepository.revokeFamily(existing.getFamilyId(), now);
            throw new BusinessException(
                    ErrorCode.TOKEN_EXPIRED, "Refresh token đã bị thu hồi; toàn bộ phiên đăng nhập đã bị hủy");
        }

        if (existing.getExpiresAt().isBefore(now)) {
            existing.setRevokedAt(now);
            refreshTokenRepository.save(existing);
            throw new BusinessException(ErrorCode.TOKEN_EXPIRED);
        }

        User user = existing.getUser();
        if (user.getStatus() == UserStatus.LOCKED) {
            refreshTokenRepository.revokeFamily(existing.getFamilyId(), now);
            throw new BusinessException(ErrorCode.ACCOUNT_LOCKED);
        }

        existing.setRevokedAt(now);
        refreshTokenRepository.save(existing);
        return issueTokenPair(user, existing.getFamilyId());
    }

    @Transactional
    public void logout(RefreshTokenRequest request) {
        Instant now = Instant.now(clock);
        String tokenHash = HmacUtil.sha256Hex(request.refreshToken());
        refreshTokenRepository
                .findByTokenHash(tokenHash)
                .ifPresent(rt -> refreshTokenRepository.revokeFamily(rt.getFamilyId(), now));
    }

    @Transactional
    public void forgotPassword(ForgotPasswordRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        userRepository.findByEmailIgnoreCase(normalizedEmail).ifPresent(user -> {
            String rawToken = generateSecureToken();
            Instant expiresAt = Instant.now(clock)
                    .plus(properties.getSecurity().getPasswordResetTtlMinutes(), ChronoUnit.MINUTES);

            PasswordResetToken token = PasswordResetToken.builder()
                    .user(user)
                    .tokenHash(HmacUtil.sha256Hex(rawToken))
                    .expiresAt(expiresAt)
                    .build();
            passwordResetTokenRepository.save(token);
            emailService.sendPasswordResetEmail(user.getEmail(), rawToken);
        });
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        Instant now = Instant.now(clock);
        String tokenHash = HmacUtil.sha256Hex(request.token());
        PasswordResetToken resetToken = passwordResetTokenRepository
                .findByTokenHash(tokenHash)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_RESET_TOKEN));

        if (resetToken.isUsed() || resetToken.getExpiresAt().isBefore(now)) {
            throw new BusinessException(ErrorCode.INVALID_RESET_TOKEN);
        }

        User user = resetToken.getUser();
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);

        resetToken.setUsedAt(now);
        passwordResetTokenRepository.save(resetToken);
        refreshTokenRepository.revokeAllByUserId(user.getId(), now);
    }

    private AuthResponse issueTokenPair(User user, String familyId) {
        Instant now = Instant.now(clock);
        String accessToken = jwtProvider.generateAccessToken(user);
        String rawRefreshToken = generateSecureToken();

        RefreshToken refreshToken = RefreshToken.builder()
                .user(user)
                .tokenHash(HmacUtil.sha256Hex(rawRefreshToken))
                .familyId(familyId)
                .expiresAt(now.plus(properties.getSecurity().getJwt().getRefreshTokenTtlDays(), ChronoUnit.DAYS))
                .build();
        refreshTokenRepository.save(refreshToken);

        return new AuthResponse(
                accessToken,
                rawRefreshToken,
                "Bearer",
                jwtProvider.getAccessTokenTtlSeconds(),
                userMapper.toProfileResponse(user));
    }

    private String generateSecureToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
