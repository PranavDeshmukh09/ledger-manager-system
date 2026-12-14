package com.ledgerflow.reconciliation;

import com.ledgerflow.ledger.LedgerEntryRepository;
import com.ledgerflow.tenant.TenantContext;
import com.ledgerflow.tenant.TenantRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReconciliationServiceTest {

    @Mock
    private LedgerEntryRepository ledgerEntryRepository;

    @Mock
    private TenantRepository tenantRepository;

    private ReconciliationService reconciliationService;

    @BeforeEach
    void setUp() {
        reconciliationService = new ReconciliationService(ledgerEntryRepository, tenantRepository);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void reportsHealthyWhenDebitsEqualCredits() {
        UUID tenantId = UUID.randomUUID();
        TenantContext.setTenantId(tenantId);

        LedgerEntryRepository.CurrencyReconciliationProjection usdRow = row("USD", "1500.0000", "1500.0000");
        when(ledgerEntryRepository.summarizeByCurrency(tenantId)).thenReturn(List.of(usdRow));
        when(ledgerEntryRepository.findUnbalancedTransactionGroupCounts(tenantId)).thenReturn(List.of());

        ReconciliationReport report = reconciliationService.reconcileCurrentTenant();

        assertThat(report.healthy()).isTrue();
        assertThat(report.discrepancyCount()).isZero();
        assertThat(report.currencySummaries()).hasSize(1);
        assertThat(report.currencySummaries().get(0).balanced()).isTrue();
    }

    @Test
    void reportsDiscrepanciesWhenDebitsAndCreditsMismatch() {
        UUID tenantId = UUID.randomUUID();
        TenantContext.setTenantId(tenantId);

        LedgerEntryRepository.CurrencyReconciliationProjection usdRow = row("USD", "1500.0000", "1400.0000");
        when(ledgerEntryRepository.summarizeByCurrency(tenantId)).thenReturn(List.of(usdRow));
        when(ledgerEntryRepository.findUnbalancedTransactionGroupCounts(tenantId)).thenReturn(List.of(1L));

        ReconciliationReport report = reconciliationService.reconcileCurrentTenant();

        assertThat(report.healthy()).isFalse();
        assertThat(report.discrepancyCount()).isEqualTo(1L);
        assertThat(report.currencySummaries().get(0).balanced()).isFalse();
    }

    private LedgerEntryRepository.CurrencyReconciliationProjection row(
            String currency,
            String debit,
            String credit
    ) {
        return new LedgerEntryRepository.CurrencyReconciliationProjection() {
            @Override
            public String getCurrency() {
                return currency;
            }

            @Override
            public BigDecimal getTotalDebit() {
                return new BigDecimal(debit);
            }

            @Override
            public BigDecimal getTotalCredit() {
                return new BigDecimal(credit);
            }
        };
    }
}
