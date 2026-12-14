package com.ledgerflow.common.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record SubscriptionPaymentFailedEvent(
        UUID tenantId,
        UUID subscriptionId,
        UUID subscriberAccountId,
        BigDecimal amount,
        String currency,
        String reason,
        Instant occurredAt
) {
}
