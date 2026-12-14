package com.ledgerflow.subscription;

import lombok.RequiredArgsConstructor;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RecurringBillingScheduler {

    private static final Logger log = LoggerFactory.getLogger(RecurringBillingScheduler.class);

    private final SubscriptionBillingService billingService;

    @Scheduled(cron = "0 0 * * * *")
    @SchedulerLock(name = "recurringBillingJob", lockAtLeastFor = "PT1M", lockAtMostFor = "PT50M")
    public void runHourlyBilling() {
        int processed = billingService.billDueSubscriptions();
        log.info("Recurring billing job finished. Processed {} due subscriptions.", processed);
    }
}
