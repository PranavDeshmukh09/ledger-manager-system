package com.ledgerflow.common.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ExpenseReviewedEvent(
        UUID tenantId,
        UUID expenseId,
        UUID reviewerUserId,
        String outcome,
        BigDecimal amount,
        String currency,
        UUID transactionGroupId,
        String reason,
        Instant occurredAt
) {
}
