package com.ledgerflow.event;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AuditLogConsumerTest {

    @Mock
    private AuditLogRepository auditLogRepository;

    @Test
    void persistsImmutableAuditLogEntry() {
        AuditLogConsumer consumer = new AuditLogConsumer(auditLogRepository);
        UUID tenantId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        UUID entityId = UUID.randomUUID();
        Instant now = Instant.now();

        AuditEventMessage message = new AuditEventMessage(
                tenantId,
                actorId,
                "EXPENSE_REVIEWED",
                "EXPENSE",
                entityId,
                "corr-42",
                "{\"outcome\":\"APPROVE\"}",
                now
        );

        consumer.consume(message);

        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditLogRepository).save(captor.capture());

        AuditLog saved = captor.getValue();
        assertThat(saved.getTenantId()).isEqualTo(tenantId);
        assertThat(saved.getActorId()).isEqualTo(actorId);
        assertThat(saved.getEventType()).isEqualTo("EXPENSE_REVIEWED");
        assertThat(saved.getEntityId()).isEqualTo(entityId);
        assertThat(saved.getCorrelationId()).isEqualTo("corr-42");
        assertThat(saved.getPayload()).isEqualTo("{\"outcome\":\"APPROVE\"}");
        assertThat(saved.getCreatedAt()).isEqualTo(now);
    }
}
