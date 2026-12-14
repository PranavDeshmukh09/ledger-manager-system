package com.ledgerflow.ledger;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AccountRepository extends JpaRepository<Account, UUID> {

    Optional<Account> findByIdAndTenantId(UUID id, UUID tenantId);

    List<Account> findAllByTenantIdOrderByCreatedAtDesc(UUID tenantId);

    Optional<Account> findFirstByTenantIdAndAccountTypeAndCurrency(
            UUID tenantId,
            AccountType accountType,
            String currency
    );
}
