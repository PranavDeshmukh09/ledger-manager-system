package com.ledgerflow.ledger.dto;

import com.ledgerflow.ledger.AccountType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record CreateAccountRequest(
        @NotBlank @Size(max = 255) String name,
        @NotNull AccountType accountType,
        @NotBlank @Size(min = 3, max = 3) String currency,
        UUID ownerUserId,
        @DecimalMin(value = "0.0001") BigDecimal monthlySpendCap
) {
}
