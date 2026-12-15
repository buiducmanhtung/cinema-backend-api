package com.cinema.booking.auth.service;

import com.cinema.booking.config.BusinessProperties;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class LoginAttemptService {

    private static final String PREFIX = "login:fail:";

    private final StringRedisTemplate redisTemplate;
    private final BusinessProperties properties;

    public boolean isLocked(String normalizedEmail) {
        String raw = redisTemplate.opsForValue().get(PREFIX + normalizedEmail);
        if (raw == null) {
            return false;
        }
        return Integer.parseInt(raw) >= properties.getSecurity().getLogin().getMaxFailedAttempts();
    }

    public void recordFailure(String normalizedEmail) {
        String key = PREFIX + normalizedEmail;
        Long count = redisTemplate.opsForValue().increment(key);
        if (count != null && count == 1L) {
            redisTemplate.expire(
                    key, Duration.ofMinutes(properties.getSecurity().getLogin().getLockDurationMinutes()));
        }
    }

    public void clearFailures(String normalizedEmail) {
        redisTemplate.delete(PREFIX + normalizedEmail);
    }
}
