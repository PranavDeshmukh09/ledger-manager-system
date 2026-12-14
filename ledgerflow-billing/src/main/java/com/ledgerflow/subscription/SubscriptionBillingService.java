package com.ledgerflow.subscription;

import com.ledgerflow.common.exception.DomainException;
import com.ledgerflow.common.exception.ResourceNotFoundException;
import com.ledgerflow.ledger.IdempotencyService;
import com.ledgerflow.ledger.LedgerService;
import com.ledgerflow.ledger.dto.TransactionResponse;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SubscriptionBillingService {

    private static final Logger log = LoggerFactory.getLogger(SubscriptionBillingService.class);

    private final UserSubscriptionRepository subscriptionRepository;
    private final SubscriptionPlanRepository planRepository;
    private final IdempotencyService idempotencyService;
    private final LedgerService ledgerService;
    private final SubscriptionBillingProcessor billingProcessor;

    public int billDueSubscriptions() {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        List<UserSubscription> dueSubscriptions = subscriptionRepository
                .findAllByStatusAndNextBillingDateLessThanEqual(SubscriptionStatus.ACTIVE, today);

        int processedCount = 0;
        for (UserSubscription subscription : dueSubscriptions) {
            billSingleSubscription(subscription, today);
            processedCount++;
        }
        return processedCount;
    }

    void billSingleSubscription(UserSubscription subscription, LocalDate billingDate) {
        SubscriptionPlan plan = planRepository.findByIdAndTenantId(subscription.getPlanId(), subscription.getTenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Subscription plan not found."));

        String idempotencyKey = "sub-" + subscription.getId() + "-" + billingDate;
        BillingChargePayload payload = new BillingChargePayload(
                subscription.getId(),
                billingDate,
                plan.getAmount(),
                plan.getCurrency()
        );

        try {
            idempotencyService.executeIdempotent(
                    subscription.getTenantId(),
                    "subscription-billing",
                    idempotencyKey,
                    payload,
                    TransactionResponse.class,
                    () -> ledgerService.executeInternalTransfer(
                            subscription.getTenantId(),
                            subscription.getSubscriberAccountId(),
                            subscription.getRevenueAccountId(),
                            plan.getAmount(),
                            plan.getCurrency(),
                            idempotencyKey,
                            "Recurring billing for plan " + plan.getName()
                    )
            );
            billingProcessor.markBilled(subscription.getId(), billingDate, plan.getBillingCycle());
        } catch (DomainException ex) {
            log.warn("Subscription billing failed for subscription {} in tenant {}: {}",
                    subscription.getId(), subscription.getTenantId(), ex.getMessage());
            billingProcessor.markPastDueAndPublishFailure(
                    subscription.getId(),
                    plan.getAmount(),
                    plan.getCurrency(),
                    ex.getMessage()
            );
        }
    }

    private record BillingChargePayload(
            UUID subscriptionId,
            LocalDate billingDate,
            BigDecimal amount,
            String currency
    ) {
    }
}
