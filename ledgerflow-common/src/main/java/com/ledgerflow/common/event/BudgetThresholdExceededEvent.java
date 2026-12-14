package com.ledgerflow.common.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record BudgetThresholdExceededEvent(
        UUID tenantId,
        UUID accountId,
        UUID expenseId,
        BigDecimal monthlySpendCap,
        BigDecimal currentMonthlySpend,
        int thresholdPercent,
        Instant occurredAt
) {
}
