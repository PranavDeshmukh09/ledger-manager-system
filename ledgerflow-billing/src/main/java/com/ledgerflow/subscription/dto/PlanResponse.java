package com.ledgerflow.subscription.dto;

import com.ledgerflow.subscription.BillingCycle;
import com.ledgerflow.subscription.SubscriptionPlan;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PlanResponse(
        UUID id,
        UUID tenantId,
        String name,
        BigDecimal amount,
        String currency,
        BillingCycle billingCycle,
        boolean active,
        Instant createdAt
) {
    public static PlanResponse from(SubscriptionPlan plan) {
        return new PlanResponse(
                plan.getId(),
                plan.getTenantId(),
                plan.getName(),
                plan.getAmount(),
                plan.getCurrency(),
                plan.getBillingCycle(),
                plan.isActive(),
                plan.getCreatedAt()
        );
    }
}
