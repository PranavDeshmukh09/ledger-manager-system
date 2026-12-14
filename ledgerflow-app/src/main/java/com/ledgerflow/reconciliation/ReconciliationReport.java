package com.ledgerflow.reconciliation;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ReconciliationReport(
        UUID tenantId,
        boolean healthy,
        long discrepancyCount,
        List<CurrencyBalanceSummary> currencySummaries,
        Instant checkedAt
) {
    public record CurrencyBalanceSummary(
            String currency,
            BigDecimal totalDebit,
            BigDecimal totalCredit,
            boolean balanced
    ) {
    }
}
