package com.cinema.booking.common.service;

import com.cinema.booking.common.entity.IdempotencyKey;
import com.cinema.booking.common.exception.BusinessException;
import com.cinema.booking.common.exception.ErrorCode;
import com.cinema.booking.common.repository.IdempotencyKeyRepository;
import com.cinema.booking.common.util.HmacUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Optional;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class IdempotencyService {

    private final IdempotencyKeyRepository idempotencyKeyRepository;
    private final ObjectMapper objectMapper;

    @Transactional
    public <T> T execute(
            String key,
            Long userId,
            String endpoint,
            Object requestPayload,
            Class<T> responseType,
            int responseStatus,
            Supplier<T> action) {
        if (key == null || key.isBlank()) {
            return action.get();
        }
        String requestHash = computeHash(requestPayload);
        Optional<IdempotencyKey> existing =
                idempotencyKeyRepository.findByIdempotencyKeyAndUserIdAndEndpoint(key, userId, endpoint);
        if (existing.isPresent()) {
            IdempotencyKey record = existing.get();
            if (!record.getRequestHash().equals(requestHash)) {
                throw new BusinessException(
                        ErrorCode.CONFLICT, "Idempotency-Key đã được sử dụng cho yêu cầu khác");
            }
            return deserialize(record.getResponseBody(), responseType);
        }

        T result = action.get();
        IdempotencyKey saved = IdempotencyKey.builder()
                .idempotencyKey(key)
                .userId(userId)
                .endpoint(endpoint)
                .requestHash(requestHash)
                .responseStatus(responseStatus)
                .responseBody(serialize(result))
                .build();
        idempotencyKeyRepository.save(saved);
        return result;
    }

    private String computeHash(Object payload) {
        if (payload == null) {
            return HmacUtil.sha256Hex("");
        }
        return HmacUtil.sha256Hex(serialize(payload));
    }

    private String serialize(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize idempotency payload", e);
        }
    }

    private <T> T deserialize(String json, Class<T> type) {
        try {
            return objectMapper.readValue(json, type);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to deserialize idempotency response", e);
        }
    }
}
