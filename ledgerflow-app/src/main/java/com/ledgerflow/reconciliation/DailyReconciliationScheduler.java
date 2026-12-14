package com.ledgerflow.reconciliation;

import lombok.RequiredArgsConstructor;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class DailyReconciliationScheduler {

    private static final Logger log = LoggerFactory.getLogger(DailyReconciliationScheduler.class);

    private final ReconciliationService reconciliationService;

    @Scheduled(cron = "0 0 2 * * *")
    @SchedulerLock(name = "dailyReconciliationJob", lockAtLeastFor = "PT1M", lockAtMostFor = "PT30M")
    public void runDailyReconciliation() {
        List<ReconciliationReport> reports = reconciliationService.reconcileAllTenants();
        for (ReconciliationReport report : reports) {
            if (!report.healthy()) {
                log.error("Ledger reconciliation discrepancy detected for tenant {}: {} discrepancies",
                        report.tenantId(), report.discrepancyCount());
            }
        }
        log.info("Daily ledger reconciliation completed for {} tenants.", reports.size());
    }
}
