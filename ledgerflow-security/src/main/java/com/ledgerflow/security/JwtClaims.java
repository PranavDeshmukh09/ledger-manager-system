package com.ledgerflow.security;

import com.ledgerflow.user.Role;

import java.util.UUID;

public record JwtClaims(
        UUID userId,
        UUID tenantId,
        String email,
        Role role
) {
}
