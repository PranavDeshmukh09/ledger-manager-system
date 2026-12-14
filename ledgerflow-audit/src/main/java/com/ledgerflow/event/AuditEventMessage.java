package com.ledgerflow.event;

import java.time.Instant;
import java.util.UUID;

public record AuditEventMessage(
        UUID tenantId,
        UUID actorId,
        String eventType,
        String entityType,
        UUID entityId,
        String correlationId,
        String payloadJson,
        Instant occurredAt
) {
}
