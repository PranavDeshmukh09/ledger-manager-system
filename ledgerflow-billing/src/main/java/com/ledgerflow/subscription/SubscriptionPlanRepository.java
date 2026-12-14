package com.ledgerflow.subscription;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SubscriptionPlanRepository extends JpaRepository<SubscriptionPlan, UUID> {

    Optional<SubscriptionPlan> findByIdAndTenantId(UUID id, UUID tenantId);

    List<SubscriptionPlan> findAllByTenantIdOrderByCreatedAtDesc(UUID tenantId);
}
