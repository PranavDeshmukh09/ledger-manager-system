package com.ledgerflow.common.web;

import org.slf4j.MDC;

import java.time.Instant;

public record ApiResponse<T>(
        boolean success,
        T data,
        Instant timestamp,
        String correlationId
) {
    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(
                true,
                data,
                Instant.now(),
                MDC.get(CorrelationIdFilter.MDC_KEY)
        );
    }
}
