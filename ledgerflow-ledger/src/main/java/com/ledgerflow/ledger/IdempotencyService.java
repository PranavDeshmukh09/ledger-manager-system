package com.ledgerflow.ledger;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ledgerflow.common.exception.DomainException;
import com.ledgerflow.common.exception.IdempotencyConflictException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.UUID;
import java.util.function.Supplier;

@Service
@RequiredArgsConstructor
public class IdempotencyService {

    private static final Duration CACHE_TTL = Duration.ofHours(24);
    private static final Duration LOCK_TTL = Duration.ofSeconds(30);

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public <T> T executeIdempotent(
            UUID tenantId,
            String operation,
            String idempotencyKey,
            Object payload,
            Class<T> responseType,
            Supplier<T> action
    ) {
        if (!StringUtils.hasText(idempotencyKey)) {
            throw new DomainException(
                    HttpStatus.BAD_REQUEST,
                    "missing_idempotency_key",
                    "Idempotency-Key header is required."
            );
        }

        String normalizedKey = idempotencyKey.trim();
        String cacheKey = "ledgerflow:idempotency:" + tenantId + ":" + operation + ":" + normalizedKey;
        String lockKey = "ledgerflow:idempotency:lock:" + tenantId + ":" + operation + ":" + normalizedKey;
        String payloadHash = hashPayload(payload);

        String existingJson = redisTemplate.opsForValue().get(cacheKey);
        if (existingJson != null) {
            return resolveCached(existingJson, payloadHash, responseType);
        }

        Boolean lockAcquired = redisTemplate.opsForValue().setIfAbsent(lockKey, "LOCKED", LOCK_TTL);
        if (Boolean.FALSE.equals(lockAcquired)) {
            throw new IdempotencyConflictException("A request with this Idempotency-Key is already in progress.");
        }

        try {
            String doubleCheckedJson = redisTemplate.opsForValue().get(cacheKey);
            if (doubleCheckedJson != null) {
                return resolveCached(doubleCheckedJson, payloadHash, responseType);
            }

            T result = action.get();
            storeCached(cacheKey, payloadHash, result);
            return result;
        } finally {
            redisTemplate.delete(lockKey);
        }
    }

    private <T> T resolveCached(String cachedJson, String requestHash, Class<T> responseType) {
        try {
            CachedIdempotencyRecord record = objectMapper.readValue(cachedJson, CachedIdempotencyRecord.class);
            if (!record.payloadHash().equals(requestHash)) {
                throw new IdempotencyConflictException(
                        "Idempotency-Key has already been used with a different request payload."
                );
            }
            return objectMapper.readValue(record.responseJson(), responseType);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to deserialize cached idempotency response.", ex);
        }
    }

    private <T> void storeCached(String cacheKey, String payloadHash, T response) {
        try {
            String responseJson = objectMapper.writeValueAsString(response);
            String recordJson = objectMapper.writeValueAsString(new CachedIdempotencyRecord(payloadHash, responseJson));
            redisTemplate.opsForValue().set(cacheKey, recordJson, CACHE_TTL);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize idempotency response.", ex);
        }
    }

    String hashPayload(Object payload) {
        try {
            byte[] serialized = objectMapper.writeValueAsBytes(payload);
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(serialized);
            return HexFormat.of().formatHex(digest);
        } catch (JsonProcessingException | NoSuchAlgorithmException ex) {
            throw new IllegalStateException("Failed to hash request payload.", ex);
        }
    }

    private record CachedIdempotencyRecord(String payloadHash, String responseJson) {
    }
}
