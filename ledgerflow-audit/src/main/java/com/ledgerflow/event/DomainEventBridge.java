package com.ledgerflow.event;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ledgerflow.common.event.BudgetThresholdExceededEvent;
import com.ledgerflow.common.event.ExpenseReviewedEvent;
import com.ledgerflow.common.event.SubscriptionPaymentFailedEvent;
import com.ledgerflow.common.event.TransactionCompletedEvent;
import com.ledgerflow.common.web.CorrelationIdFilter;
import com.ledgerflow.security.LedgerFlowUserPrincipal;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Instant;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class DomainEventBridge {

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onTransactionCompleted(TransactionCompletedEvent event) {
        publish(
                "ledgerflow.transaction.completed",
                event.tenantId(),
                currentActorId(),
                "TRANSACTION_COMPLETED",
                "LEDGER_TRANSACTION",
                event.transactionGroupId(),
                event,
                event.occurredAt()
        );
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onExpenseReviewed(ExpenseReviewedEvent event) {
        publish(
                "ledgerflow.expense.reviewed",
                event.tenantId(),
                event.reviewerUserId(),
                "EXPENSE_REVIEWED",
                "EXPENSE",
                event.expenseId(),
                event,
                event.occurredAt()
        );
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onBudgetThresholdExceeded(BudgetThresholdExceededEvent event) {
        publish(
                "ledgerflow.budget.exceeded",
                event.tenantId(),
                currentActorId(),
                "BUDGET_THRESHOLD_EXCEEDED",
                "ACCOUNT",
                event.accountId(),
                event,
                event.occurredAt()
        );
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onSubscriptionPaymentFailed(SubscriptionPaymentFailedEvent event) {
        publish(
                "ledgerflow.subscription.payment_failed",
                event.tenantId(),
                null,
                "SUBSCRIPTION_PAYMENT_FAILED",
                "SUBSCRIPTION",
                event.subscriptionId(),
                event,
                event.occurredAt()
        );
    }

    private void publish(
            String routingKey,
            UUID tenantId,
            UUID actorId,
            String eventType,
            String entityType,
            UUID entityId,
            Object payload,
            Instant occurredAt
    ) {
        AuditEventMessage message = new AuditEventMessage(
                tenantId,
                actorId,
                eventType,
                entityType,
                entityId,
                MDC.get(CorrelationIdFilter.MDC_KEY),
                serializePayload(payload),
                occurredAt
        );
        rabbitTemplate.convertAndSend(RabbitMqConfig.EVENTS_EXCHANGE, routingKey, message);
    }

    private UUID currentActorId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof LedgerFlowUserPrincipal principal) {
            return principal.userId();
        }
        return null;
    }

    private String serializePayload(Object payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize domain event payload.", ex);
        }
    }
}
