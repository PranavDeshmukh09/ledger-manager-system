package com.ledgerflow.user.dto;

import com.ledgerflow.user.Role;

import java.util.UUID;

public record AuthResponse(
        String accessToken,
        String tokenType,
        long expiresInMs,
        UUID tenantId,
        UUID userId,
        UUID treasuryAccountId,
        Role role
) {
}
