package com.ledgerflow.user.dto;

import com.ledgerflow.user.Role;
import com.ledgerflow.user.User;

import java.util.UUID;

public record UserResponse(
        UUID id,
        UUID tenantId,
        String email,
        String fullName,
        Role role,
        boolean active,
        UUID walletAccountId
) {
    public static UserResponse from(User user, UUID walletAccountId) {
        return new UserResponse(
                user.getId(),
                user.getTenantId(),
                user.getEmail(),
                user.getFullName(),
                user.getRole(),
                user.isActive(),
                walletAccountId
        );
    }
}
