package com.ledgerflow.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.ledgerflow.common.event.TransactionCompletedEvent;
import com.ledgerflow.common.web.CorrelationIdFilter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class DomainEventBridgeTest {

    @Mock
    private RabbitTemplate rabbitTemplate;

    private DomainEventBridge bridge;

    @BeforeEach
    void setUp() {
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        bridge = new DomainEventBridge(rabbitTemplate, mapper);
    }

    @AfterEach
    void tearDown() {
        MDC.clear();
    }

    @Test
    void publishesTransactionCompletedEventToRabbitMqExchange() {
        MDC.put(CorrelationIdFilter.MDC_KEY, "corr-abc-123");
        UUID tenantId = UUID.randomUUID();
        UUID txGroupId = UUID.randomUUID();

        TransactionCompletedEvent event = new TransactionCompletedEvent(
                tenantId,
                txGroupId,
                UUID.randomUUID(),
                UUID.randomUUID(),
                new BigDecimal("450.0000"),
                "USD",
                "ref-1",
                Instant.now()
        );

        bridge.onTransactionCompleted(event);

        ArgumentCaptor<AuditEventMessage> captor = ArgumentCaptor.forClass(AuditEventMessage.class);
        verify(rabbitTemplate).convertAndSend(
                eq(RabbitMqConfig.EVENTS_EXCHANGE),
                eq("ledgerflow.transaction.completed"),
                captor.capture()
        );

        AuditEventMessage sent = captor.getValue();
        assertThat(sent.tenantId()).isEqualTo(tenantId);
        assertThat(sent.entityId()).isEqualTo(txGroupId);
        assertThat(sent.eventType()).isEqualTo("TRANSACTION_COMPLETED");
        assertThat(sent.correlationId()).isEqualTo("corr-abc-123");
        assertThat(sent.payloadJson()).contains("450.0000");
    }
}
