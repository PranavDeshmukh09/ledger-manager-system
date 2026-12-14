package com.ledgerflow.event;

import java.time.Instant;
import java.util.UUID;

public record AuditLogResponse(
        UUID id,
        UUID tenantId,
        UUID actorId,
        String eventType,
        String entityType,
        UUID entityId,
        String correlationId,
        String payload,
        Instant createdAt
) {
    public static AuditLogResponse from(AuditLog log) {
        return new AuditLogResponse(
                log.getId(),
                log.getTenantId(),
                log.getActorId(),
                log.getEventType(),
                log.getEntityType(),
                log.getEntityId(),
                log.getCorrelationId(),
                log.getPayload(),
                log.getCreatedAt()
        );
    }
}
