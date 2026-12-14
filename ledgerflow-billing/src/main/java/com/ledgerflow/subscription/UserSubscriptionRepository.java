package com.ledgerflow.subscription;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserSubscriptionRepository extends JpaRepository<UserSubscription, UUID> {

    Optional<UserSubscription> findByIdAndTenantId(UUID id, UUID tenantId);

    List<UserSubscription> findAllByTenantIdOrderByCreatedAtDesc(UUID tenantId);

    List<UserSubscription> findAllByStatusAndNextBillingDateLessThanEqual(
            SubscriptionStatus status,
            LocalDate billingDate
    );
}
