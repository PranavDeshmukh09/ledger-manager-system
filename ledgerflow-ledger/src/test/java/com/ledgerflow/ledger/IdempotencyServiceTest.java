package com.ledgerflow.ledger;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.ledgerflow.common.exception.DomainException;
import com.ledgerflow.common.exception.IdempotencyConflictException;
import com.ledgerflow.ledger.dto.TransactionResponse;
import com.ledgerflow.ledger.dto.TransferRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IdempotencyServiceTest {

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    private IdempotencyService idempotencyService;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        idempotencyService = new IdempotencyService(redisTemplate, objectMapper);
    }

    @Test
    void requiresIdempotencyKeyHeader() {
        TransferRequest request = new TransferRequest(
                UUID.randomUUID(),
                UUID.randomUUID(),
                new BigDecimal("100.00"),
                "USD",
                "ref-1",
                "test"
        );

        assertThatThrownBy(() -> idempotencyService.executeIdempotent(
                UUID.randomUUID(),
                "transfer",
                " ",
                request,
                TransactionResponse.class,
                () -> null
        )).isInstanceOf(DomainException.class);
    }

    @Test
    void returnsCachedResponseForMatchingPayloadAndRejectsMismatchedPayload() throws Exception {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        UUID tenantId = UUID.randomUUID();
        UUID src = UUID.randomUUID();
        UUID dst = UUID.randomUUID();
        TransferRequest request = new TransferRequest(src, dst, new BigDecimal("50.0000"), "USD", "ref-1", "pay");

        TransactionResponse expected = new TransactionResponse(
                UUID.randomUUID(),
                tenantId,
                src,
                dst,
                new BigDecimal("50.0000"),
                "USD",
                new BigDecimal("50.0000"),
                new BigDecimal("150.0000"),
                "ref-1",
                Instant.now()
        );

        when(valueOperations.get(anyString())).thenReturn(null);
        when(valueOperations.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(true);

        AtomicInteger calls = new AtomicInteger();
        TransactionResponse first = idempotencyService.executeIdempotent(
                tenantId,
                "transfer",
                "key-123",
                request,
                TransactionResponse.class,
                () -> {
                    calls.incrementAndGet();
                    return expected;
                }
        );

        assertThat(first.transactionGroupId()).isEqualTo(expected.transactionGroupId());
        assertThat(calls.get()).isEqualTo(1);
        verify(redisTemplate).delete("ledgerflow:idempotency:lock:" + tenantId + ":transfer:key-123");

        String payloadHash = idempotencyService.hashPayload(request);
        String cachedEnvelope = objectMapper.writeValueAsString(
                java.util.Map.of(
                        "payloadHash", payloadHash,
                        "responseJson", objectMapper.writeValueAsString(expected)
                )
        );
        when(valueOperations.get("ledgerflow:idempotency:" + tenantId + ":transfer:key-123"))
                .thenReturn(cachedEnvelope);

        TransactionResponse replay = idempotencyService.executeIdempotent(
                tenantId,
                "transfer",
                "key-123",
                request,
                TransactionResponse.class,
                () -> {
                    calls.incrementAndGet();
                    return expected;
                }
        );
        assertThat(replay.transactionGroupId()).isEqualTo(expected.transactionGroupId());
        assertThat(calls.get()).isEqualTo(1);

        TransferRequest differentPayload = new TransferRequest(
                src, dst, new BigDecimal("75.0000"), "USD", "ref-1", "pay"
        );
        assertThatThrownBy(() -> idempotencyService.executeIdempotent(
                tenantId,
                "transfer",
                "key-123",
                differentPayload,
                TransactionResponse.class,
                () -> expected
        )).isInstanceOf(IdempotencyConflictException.class);
    }
}
