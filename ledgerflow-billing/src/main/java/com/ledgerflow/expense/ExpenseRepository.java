package com.ledgerflow.expense;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

public interface ExpenseRepository extends JpaRepository<Expense, UUID> {

    Optional<Expense> findByIdAndTenantId(UUID id, UUID tenantId);

    Page<Expense> findAllByTenantIdOrderByCreatedAtDesc(UUID tenantId, Pageable pageable);

    @Query("""
            SELECT COALESCE(SUM(e.amount), 0)
            FROM Expense e
            WHERE e.tenantId = :tenantId
              AND e.sourceAccountId = :sourceAccountId
              AND e.status IN :statuses
              AND e.createdAt >= :monthStart
            """)
    BigDecimal sumSpendSince(
            @Param("tenantId") UUID tenantId,
            @Param("sourceAccountId") UUID sourceAccountId,
            @Param("statuses") Collection<ExpenseStatus> statuses,
            @Param("monthStart") Instant monthStart
    );
}
