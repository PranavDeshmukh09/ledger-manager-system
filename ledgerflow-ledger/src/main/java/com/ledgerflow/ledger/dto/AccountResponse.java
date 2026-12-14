package com.ledgerflow.ledger.dto;

import com.ledgerflow.ledger.Account;
import com.ledgerflow.ledger.AccountStatus;
import com.ledgerflow.ledger.AccountType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record AccountResponse(
        UUID id,
        UUID tenantId,
        UUID ownerUserId,
        String name,
        AccountType accountType,
        String currency,
        BigDecimal balance,
        BigDecimal monthlySpendCap,
        AccountStatus status,
        Instant createdAt
) {
    public static AccountResponse from(Account account) {
        return new AccountResponse(
                account.getId(),
                account.getTenantId(),
                account.getOwnerUserId(),
                account.getName(),
                account.getAccountType(),
                account.getCurrency(),
                account.getBalance(),
                account.getMonthlySpendCap(),
                account.getStatus(),
                account.getCreatedAt()
        );
    }
}
