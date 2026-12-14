package com.ledgerflow.event;

import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class AuditLogConsumer {

    private final AuditLogRepository auditLogRepository;

    @RabbitListener(queues = RabbitMqConfig.AUDIT_QUEUE)
    @Transactional
    public void consume(AuditEventMessage message) {
        AuditLog entry = new AuditLog();
        entry.setTenantId(message.tenantId());
        entry.setActorId(message.actorId());
        entry.setEventType(message.eventType());
        entry.setEntityType(message.entityType());
        entry.setEntityId(message.entityId());
        entry.setCorrelationId(message.correlationId());
        entry.setPayload(message.payloadJson());
        entry.setCreatedAt(message.occurredAt());
        auditLogRepository.save(entry);
    }
}
