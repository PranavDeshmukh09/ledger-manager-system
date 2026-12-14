package com.ledgerflow.subscription;

import com.ledgerflow.common.exception.InsufficientFundsException;
import com.ledgerflow.ledger.IdempotencyService;
import com.ledgerflow.ledger.LedgerService;
import com.ledgerflow.ledger.dto.TransactionResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SubscriptionBillingServiceTest {

    @Mock
    private UserSubscriptionRepository subscriptionRepository;

    @Mock
    private SubscriptionPlanRepository planRepository;

    @Mock
    private IdempotencyService idempotencyService;

    @Mock
    private LedgerService ledgerService;

    @Mock
    private SubscriptionBillingProcessor billingProcessor;

    private SubscriptionBillingService billingService;

    @BeforeEach
    void setUp() {
        billingService = new SubscriptionBillingService(
                subscriptionRepository,
                planRepository,
                idempotencyService,
                ledgerService,
                billingProcessor
        );
    }

    @Test
    void billsDueSubscriptionWithDeterministicIdempotencyKey() {
        UUID tenantId = UUID.randomUUID();
        UUID planId = UUID.randomUUID();
        UUID subId = UUID.randomUUID();
        UUID subscriberId = UUID.randomUUID();
        UUID revenueId = UUID.randomUUID();
        LocalDate today = LocalDate.now(ZoneOffset.UTC);

        SubscriptionPlan plan = new SubscriptionPlan();
        plan.setId(planId);
        plan.setTenantId(tenantId);
        plan.setName("Enterprise Monthly");
        plan.setAmount(new BigDecimal("199.0000"));
        plan.setCurrency("USD");
        plan.setBillingCycle(BillingCycle.MONTHLY);

        UserSubscription sub = new UserSubscription();
        sub.setId(subId);
        sub.setTenantId(tenantId);
        sub.setPlanId(planId);
        sub.setSubscriberAccountId(subscriberId);
        sub.setRevenueAccountId(revenueId);
        sub.setStatus(SubscriptionStatus.ACTIVE);
        sub.setNextBillingDate(today);

        String expectedKey = "sub-" + subId + "-" + today;
        TransactionResponse tx = new TransactionResponse(
                UUID.randomUUID(), tenantId, subscriberId, revenueId,
                new BigDecimal("199.0000"), "USD",
                new BigDecimal("801.0000"), new BigDecimal("199.0000"),
                expectedKey, Instant.now()
        );

        when(subscriptionRepository.findAllByStatusAndNextBillingDateLessThanEqual(SubscriptionStatus.ACTIVE, today))
                .thenReturn(List.of(sub));
        when(planRepository.findByIdAndTenantId(planId, tenantId)).thenReturn(Optional.of(plan));
        when(idempotencyService.executeIdempotent(
                eq(tenantId),
                eq("subscription-billing"),
                eq(expectedKey),
                any(),
                eq(TransactionResponse.class),
                any()
        )).thenAnswer(inv -> {
            @SuppressWarnings("unchecked")
            Supplier<TransactionResponse> supplier = inv.getArgument(5);
            return supplier.get();
        });
        when(ledgerService.executeInternalTransfer(
                tenantId, subscriberId, revenueId,
                new BigDecimal("199.0000"), "USD", expectedKey, "Recurring billing for plan Enterprise Monthly"
        )).thenReturn(tx);

        int count = billingService.billDueSubscriptions();

        assertThat(count).isEqualTo(1);
        verify(billingProcessor).markBilled(subId, today, BillingCycle.MONTHLY);
    }

    @Test
    void marksPastDueAndPublishesFailureOnInsufficientFunds() {
        UUID tenantId = UUID.randomUUID();
        UUID planId = UUID.randomUUID();
        UUID subId = UUID.randomUUID();
        UUID subscriberId = UUID.randomUUID();
        UUID revenueId = UUID.randomUUID();
        LocalDate today = LocalDate.now(ZoneOffset.UTC);

        SubscriptionPlan plan = new SubscriptionPlan();
        plan.setId(planId);
        plan.setTenantId(tenantId);
        plan.setName("Annual Pro");
        plan.setAmount(new BigDecimal("1200.0000"));
        plan.setCurrency("USD");
        plan.setBillingCycle(BillingCycle.ANNUAL);

        UserSubscription sub = new UserSubscription();
        sub.setId(subId);
        sub.setTenantId(tenantId);
        sub.setPlanId(planId);
        sub.setSubscriberAccountId(subscriberId);
        sub.setRevenueAccountId(revenueId);
        sub.setStatus(SubscriptionStatus.ACTIVE);
        sub.setNextBillingDate(today);

        String expectedKey = "sub-" + subId + "-" + today;

        when(subscriptionRepository.findAllByStatusAndNextBillingDateLessThanEqual(SubscriptionStatus.ACTIVE, today))
                .thenReturn(List.of(sub));
        when(planRepository.findByIdAndTenantId(planId, tenantId)).thenReturn(Optional.of(plan));
        when(idempotencyService.executeIdempotent(
                eq(tenantId),
                eq("subscription-billing"),
                eq(expectedKey),
                any(),
                eq(TransactionResponse.class),
                any()
        )).thenThrow(new InsufficientFundsException("Insufficient balance on source account."));

        int count = billingService.billDueSubscriptions();

        assertThat(count).isEqualTo(1);
        verify(billingProcessor).markPastDueAndPublishFailure(
                subId,
                new BigDecimal("1200.0000"),
                "USD",
                "Insufficient balance on source account."
        );
    }
}
