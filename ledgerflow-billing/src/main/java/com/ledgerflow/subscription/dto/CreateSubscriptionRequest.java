package com.ledgerflow.subscription.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.UUID;

public record CreateSubscriptionRequest(
        @NotNull UUID planId,
        @NotNull UUID subscriberAccountId,
        @NotNull UUID revenueAccountId,
        LocalDate startDate
) {
}
