package com.ledgerflow.subscription.dto;

import com.ledgerflow.subscription.SubscriptionStatus;
import com.ledgerflow.subscription.UserSubscription;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record SubscriptionResponse(
        UUID id,
        UUID tenantId,
        UUID planId,
        UUID subscriberAccountId,
        UUID revenueAccountId,
        SubscriptionStatus status,
        LocalDate nextBillingDate,
        Instant lastBilledAt,
        Instant createdAt
) {
    public static SubscriptionResponse from(UserSubscription sub) {
        return new SubscriptionResponse(
                sub.getId(),
                sub.getTenantId(),
                sub.getPlanId(),
                sub.getSubscriberAccountId(),
                sub.getRevenueAccountId(),
                sub.getStatus(),
                sub.getNextBillingDate(),
                sub.getLastBilledAt(),
                sub.getCreatedAt()
        );
    }
}
