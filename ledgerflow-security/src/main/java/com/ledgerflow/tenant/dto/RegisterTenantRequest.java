package com.ledgerflow.tenant.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record RegisterTenantRequest(
        @NotBlank @Size(max = 255) String tenantName,
        @NotBlank @Size(min = 3, max = 100)
        @Pattern(regexp = "^[a-z0-9-]+$", message = "Slug must contain only lowercase letters, digits, and hyphens.")
        String slug,
        @NotBlank
        @Pattern(regexp = "^(USD|INR)$", message = "Default currency must be USD or INR.")
        String currency,
        @NotBlank @Size(max = 255) String adminFullName,
        @NotBlank @Email @Size(max = 255) String adminEmail,
        @NotBlank @Size(min = 8, max = 128) String password,
        @DecimalMin(value = "0.0000") BigDecimal autoApprovalLimit
) {
}
