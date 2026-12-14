package com.ledgerflow.subscription;

import com.ledgerflow.common.event.SubscriptionPaymentFailedEvent;
import com.ledgerflow.common.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SubscriptionBillingProcessor {

    private final UserSubscriptionRepository subscriptionRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public void markBilled(UUID subscriptionId, LocalDate billingDate, BillingCycle cycle) {
        UserSubscription sub = subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription not found."));
        LocalDate nextDate = cycle == BillingCycle.ANNUAL
                ? billingDate.plusYears(1)
                : billingDate.plusMonths(1);
        sub.setNextBillingDate(nextDate);
        sub.setLastBilledAt(Instant.now());
        subscriptionRepository.save(sub);
    }

    @Transactional
    public void markPastDueAndPublishFailure(
            UUID subscriptionId,
            BigDecimal amount,
            String currency,
            String reason
    ) {
        UserSubscription sub = subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription not found."));
        sub.setStatus(SubscriptionStatus.PAST_DUE);
        subscriptionRepository.save(sub);

        eventPublisher.publishEvent(new SubscriptionPaymentFailedEvent(
                sub.getTenantId(),
                sub.getId(),
                sub.getSubscriberAccountId(),
                amount,
                currency,
                reason,
                Instant.now()
        ));
    }
}
