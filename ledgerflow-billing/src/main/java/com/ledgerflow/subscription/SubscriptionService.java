package com.ledgerflow.subscription;

import com.ledgerflow.common.exception.DomainException;
import com.ledgerflow.common.exception.ResourceNotFoundException;
import com.ledgerflow.ledger.Account;
import com.ledgerflow.ledger.AccountRepository;
import com.ledgerflow.ledger.MoneyUtils;
import com.ledgerflow.subscription.dto.CreatePlanRequest;
import com.ledgerflow.subscription.dto.CreateSubscriptionRequest;
import com.ledgerflow.subscription.dto.PlanResponse;
import com.ledgerflow.subscription.dto.SubscriptionResponse;
import com.ledgerflow.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SubscriptionService {

    private final SubscriptionPlanRepository planRepository;
    private final UserSubscriptionRepository subscriptionRepository;
    private final AccountRepository accountRepository;

    @Transactional
    public PlanResponse createPlan(CreatePlanRequest request) {
        UUID tenantId = TenantContext.requireTenantId();
        SubscriptionPlan plan = new SubscriptionPlan();
        plan.setTenantId(tenantId);
        plan.setName(request.name().trim());
        plan.setAmount(MoneyUtils.normalizePositiveAmount(request.amount()));
        plan.setCurrency(MoneyUtils.normalizeCurrency(request.currency()));
        plan.setBillingCycle(request.billingCycle());
        plan.setActive(true);
        return PlanResponse.from(planRepository.save(plan));
    }

    @Transactional(readOnly = true)
    public List<PlanResponse> listPlans() {
        UUID tenantId = TenantContext.requireTenantId();
        return planRepository.findAllByTenantIdOrderByCreatedAtDesc(tenantId).stream()
                .map(PlanResponse::from)
                .toList();
    }

    @Transactional
    public SubscriptionResponse createSubscription(CreateSubscriptionRequest request) {
        UUID tenantId = TenantContext.requireTenantId();
        SubscriptionPlan plan = planRepository.findByIdAndTenantId(request.planId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription plan not found."));
        if (!plan.isActive()) {
            throw new DomainException(HttpStatus.UNPROCESSABLE_ENTITY, "plan_inactive", "Subscription plan is inactive.");
        }

        Account subscriber = accountRepository.findByIdAndTenantId(request.subscriberAccountId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Subscriber account not found."));
        Account revenue = accountRepository.findByIdAndTenantId(request.revenueAccountId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Revenue account not found."));

        if (!subscriber.getCurrency().equalsIgnoreCase(plan.getCurrency())
                || !revenue.getCurrency().equalsIgnoreCase(plan.getCurrency())) {
            throw new DomainException(
                    HttpStatus.BAD_REQUEST,
                    "currency_mismatch",
                    "Subscriber and revenue accounts must match the plan currency."
            );
        }

        UserSubscription sub = new UserSubscription();
        sub.setTenantId(tenantId);
        sub.setPlanId(plan.getId());
        sub.setSubscriberAccountId(subscriber.getId());
        sub.setRevenueAccountId(revenue.getId());
        sub.setStatus(SubscriptionStatus.ACTIVE);
        sub.setNextBillingDate(
                request.startDate() != null ? request.startDate() : LocalDate.now(ZoneOffset.UTC)
        );
        return SubscriptionResponse.from(subscriptionRepository.save(sub));
    }

    @Transactional(readOnly = true)
    public List<SubscriptionResponse> listSubscriptions() {
        UUID tenantId = TenantContext.requireTenantId();
        return subscriptionRepository.findAllByTenantIdOrderByCreatedAtDesc(tenantId).stream()
                .map(SubscriptionResponse::from)
                .toList();
    }

    @Transactional
    public SubscriptionResponse cancelSubscription(UUID subscriptionId) {
        UUID tenantId = TenantContext.requireTenantId();
        UserSubscription sub = subscriptionRepository.findByIdAndTenantId(subscriptionId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Subscription not found."));
        sub.setStatus(SubscriptionStatus.CANCELLED);
        return SubscriptionResponse.from(subscriptionRepository.save(sub));
    }
}
