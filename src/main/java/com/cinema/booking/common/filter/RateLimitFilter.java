package com.cinema.booking.common.filter;

import com.cinema.booking.common.dto.ErrorResponse;
import com.cinema.booking.common.exception.ErrorCode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Slf4j
@Component
@RequiredArgsConstructor
public class RateLimitFilter extends OncePerRequestFilter {

    private static final int HOLD_LIMIT_PER_MINUTE = 30;
    private static final int AUTH_LIMIT_PER_MINUTE = 20;

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        if ("POST".equalsIgnoreCase(request.getMethod())) {
            String path = request.getRequestURI();
            Integer limit = resolveLimit(path);
            if (limit != null && isRateLimited(request, path, limit)) {
                response.setStatus(ErrorCode.RATE_LIMITED.getHttpStatus().value());
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                ErrorResponse body = new ErrorResponse(
                        ErrorCode.RATE_LIMITED.name(),
                        ErrorCode.RATE_LIMITED.getDefaultMessage(),
                        List.of(),
                        MDC.get(CorrelationIdFilter.MDC_KEY));
                objectMapper.writeValue(response.getOutputStream(), body);
                return;
            }
        }
        filterChain.doFilter(request, response);
    }

    private Integer resolveLimit(String path) {
        if (path.matches("^/api/v1/showtimes/\\d+/holds$")) {
            return HOLD_LIMIT_PER_MINUTE;
        }
        if (path.equals("/api/v1/auth/login") || path.equals("/api/v1/auth/forgot-password")) {
            return AUTH_LIMIT_PER_MINUTE;
        }
        return null;
    }

    private boolean isRateLimited(HttpServletRequest request, String path, int limit) {
        try {
            String clientKey = request.getRemoteAddr();
            String redisKey = "ratelimit:" + path + ":" + clientKey;
            Long count = redisTemplate.opsForValue().increment(redisKey);
            if (count != null && count == 1L) {
                redisTemplate.expire(redisKey, Duration.ofMinutes(1));
            }
            return count != null && count > limit;
        } catch (Exception ex) {
            log.warn("Rate limit check skipped due to Redis error: {}", ex.getMessage());
            return false;
        }
    }
}
