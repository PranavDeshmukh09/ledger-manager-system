package com.ledgerflow.common.exception;

import org.springframework.http.HttpStatus;

public class IdempotencyConflictException extends DomainException {

    public IdempotencyConflictException(String message) {
        super(HttpStatus.CONFLICT, "idempotency_conflict", message);
    }
}
