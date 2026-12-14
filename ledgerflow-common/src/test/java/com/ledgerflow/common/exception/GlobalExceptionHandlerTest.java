package com.ledgerflow.common.exception;

import com.ledgerflow.common.web.CorrelationIdFilter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @AfterEach
    void tearDown() {
        MDC.clear();
    }

    @Test
    void mapsDomainExceptionToRfc7807ProblemDetail() {
        MDC.put(CorrelationIdFilter.MDC_KEY, "corr-999");
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/transactions/transfer");

        ProblemDetail detail = handler.handleDomainException(
                new IdempotencyConflictException("Payload mismatch for idempotency key"),
                request
        );

        assertThat(detail.getStatus()).isEqualTo(HttpStatus.CONFLICT.value());
        assertThat(detail.getProperties()).containsEntry("errorCode", "idempotency_conflict");
        assertThat(detail.getProperties()).containsEntry("correlationId", "corr-999");
        assertThat(detail.getInstance().toString()).isEqualTo("/api/v1/transactions/transfer");
    }

    @Test
    void mapsOptimisticLockFailureToConflict() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/accounts");

        ProblemDetail detail = handler.handleOptimisticLock(
                new OptimisticLockingFailureException("stale version"),
                request
        );

        assertThat(detail.getStatus()).isEqualTo(HttpStatus.CONFLICT.value());
        assertThat(detail.getProperties()).containsEntry("errorCode", "optimistic_lock_conflict");
    }
}
