package com.ledgerflow.ledger;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, UUID> {

    Page<LedgerEntry> findAllByTenantIdAndAccountIdOrderByCreatedAtDesc(
            UUID tenantId,
            UUID accountId,
            Pageable pageable
    );

    List<LedgerEntry> findAllByTenantIdAndTransactionGroupId(UUID tenantId, UUID transactionGroupId);

    @Query("""
            SELECT e.currency AS currency,
                   COALESCE(SUM(CASE WHEN e.entryType = com.ledgerflow.ledger.EntryType.DEBIT THEN e.amount ELSE 0 END), 0) AS totalDebit,
                   COALESCE(SUM(CASE WHEN e.entryType = com.ledgerflow.ledger.EntryType.CREDIT THEN e.amount ELSE 0 END), 0) AS totalCredit
            FROM LedgerEntry e
            WHERE e.tenantId = :tenantId
            GROUP BY e.currency
            """)
    List<CurrencyReconciliationProjection> summarizeByCurrency(@Param("tenantId") UUID tenantId);

    @Query("""
            SELECT COUNT(e)
            FROM LedgerEntry e
            WHERE e.tenantId = :tenantId
            GROUP BY e.transactionGroupId
            HAVING COALESCE(SUM(CASE WHEN e.entryType = com.ledgerflow.ledger.EntryType.DEBIT THEN e.amount ELSE 0 END), 0)
                <> COALESCE(SUM(CASE WHEN e.entryType = com.ledgerflow.ledger.EntryType.CREDIT THEN e.amount ELSE 0 END), 0)
            """)
    List<Long> findUnbalancedTransactionGroupCounts(@Param("tenantId") UUID tenantId);

    interface CurrencyReconciliationProjection {
        String getCurrency();

        BigDecimal getTotalDebit();

        BigDecimal getTotalCredit();
    }
}
