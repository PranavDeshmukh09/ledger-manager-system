package com.ledgerflow.reconciliation;

import com.ledgerflow.ledger.LedgerEntryRepository;
import com.ledgerflow.ledger.MoneyUtils;
import com.ledgerflow.tenant.Tenant;
import com.ledgerflow.tenant.TenantContext;
import com.ledgerflow.tenant.TenantRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ReconciliationService {

    private final LedgerEntryRepository ledgerEntryRepository;
    private final TenantRepository tenantRepository;

    @Transactional(readOnly = true)
    public ReconciliationReport reconcileCurrentTenant() {
        UUID tenantId = TenantContext.requireTenantId();
        return reconcileTenant(tenantId);
    }

    @Transactional(readOnly = true)
    public ReconciliationReport reconcileTenant(UUID tenantId) {
        List<ReconciliationReport.CurrencyBalanceSummary> summaries = ledgerEntryRepository
                .summarizeByCurrency(tenantId)
                .stream()
                .map(row -> {
                    BigDecimal debit = MoneyUtils.scale(row.getTotalDebit());
                    BigDecimal credit = MoneyUtils.scale(row.getTotalCredit());
                    boolean balanced = debit.compareTo(credit) == 0;
                    return new ReconciliationReport.CurrencyBalanceSummary(
                            row.getCurrency(),
                            debit,
                            credit,
                            balanced
                    );
                })
                .toList();

        long unbalancedGroups = ledgerEntryRepository.findUnbalancedTransactionGroupCounts(tenantId).size();
        long unbalancedCurrencies = summaries.stream().filter(s -> !s.balanced()).count();
        long discrepancyCount = Math.max(unbalancedGroups, unbalancedCurrencies);

        return new ReconciliationReport(
                tenantId,
                discrepancyCount == 0,
                discrepancyCount,
                summaries,
                Instant.now()
        );
    }

    @Transactional(readOnly = true)
    public List<ReconciliationReport> reconcileAllTenants() {
        return tenantRepository.findAll().stream()
                .map(Tenant::getId)
                .map(this::reconcileTenant)
                .toList();
    }
}
