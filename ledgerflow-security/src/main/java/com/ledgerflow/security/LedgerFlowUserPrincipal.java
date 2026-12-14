package com.ledgerflow.security;

import com.ledgerflow.user.Role;

import java.util.UUID;

public record LedgerFlowUserPrincipal(
        UUID userId,
        UUID tenantId,
        String email,
        Role role
) {
}
