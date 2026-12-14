package com.ledgerflow.common.exception;

import org.springframework.http.HttpStatus;

public class TenantAccessDeniedException extends DomainException {

    public TenantAccessDeniedException(String message) {
        super(HttpStatus.FORBIDDEN, "tenant_access_denied", message);
    }
}
