# Ledger Manager System architecture

Ledger Manager System is organized as a six-module Maven reactor paired with a React TypeScript operations console.

## Module dependency graph

```text
ledgerflow-app
 ├── ledgerflow-audit     (com.ledgerflow.event)
 ├── ledgerflow-billing   (com.ledgerflow.expense, com.ledgerflow.subscription)
 ├── ledgerflow-ledger    (com.ledgerflow.ledger)
 ├── ledgerflow-security  (com.ledgerflow.tenant, com.ledgerflow.user, com.ledgerflow.security)
 └── ledgerflow-common    (com.ledgerflow.common)
```

`ledgerflow-common` holds shared base entities, RFC 7807 `ProblemDetail` exception handling, `CorrelationIdFilter`, `AccountProvisioningPort`, and domain event records so downstream modules do not form circular dependencies.

## Multi-tenancy and security

1. `CorrelationIdFilter` (highest filter order) reads `X-Correlation-ID` or generates a UUID, stores it in SLF4J `MDC`, writes it to the response header, and removes it in a `finally` block.
2. `JwtAuthenticationFilter` parses HS256 bearer tokens via `JwtService`, sets `SecurityContextHolder` with `ROLE_<role>`, sets `TenantContext` (`ThreadLocal<UUID>`), and clears `TenantContext` and `MDC` keys in a `finally` block.
3. Every tenant-scoped repository query requires `tenantId` (`findByIdAndTenantId`, `findAllByTenantId...`), so foreign tenant IDs return `404 Not Found` rather than leaking across organizations.
4. `SecurityConfig` configures stateless sessions and `@EnableMethodSecurity`, while `SecurityExceptionHandler` maps `AccessDeniedException` (`403`) and `AuthenticationException` (`401`) to RFC 7807 `ProblemDetail`.

## Double-entry accounting and concurrency

- Every transfer or deposit posts two `ledger_entries` rows sharing a `transaction_group_id`: one `DEBIT` on the source account and one `CREDIT` on the destination account.
- Deposits debit a per-tenant `EXTERNAL_FUNDING` contra-account so `SUM(DEBIT) == SUM(CREDIT)` holds across all tenant entries.
- Monetary values use `java.math.BigDecimal` with scale `4` and `RoundingMode.HALF_EVEN`, stored as `NUMERIC(19, 4)` in PostgreSQL.
- `Account` carries `@Version` optimistic locking. `LedgerAtomicExecutor` flushes account updates with `saveAllAndFlush`, and `LedgerService` retries up to 3 times on `OptimisticLockingFailureException` when no outer transaction is active.

## Idempotency flow

`IdempotencyService` guards `POST /api/v1/transactions/transfer`, `POST /api/v1/transactions/deposit`, and scheduled subscription charges:
1. Computes a SHA-256 hex digest of the serialized request payload.
2. Checks `ledgerflow:idempotency:{tenantId}:{operation}:{key}` in Redis (24-hour TTL).
3. If present with the same payload hash, returns the cached response immediately. If the payload hash differs, throws `IdempotencyConflictException` (`409 Conflict`).
4. Acquires a 30-second lock key `ledgerflow:idempotency:lock:...` via `setIfAbsent`, runs the transaction, stores the cached result, and deletes the lock key in a `finally` block.

## Distributed scheduling and post-commit audit trail

- `RecurringBillingScheduler` runs hourly under `@SchedulerLock` backed by PostgreSQL `shedlock` (`JdbcTemplateLockProvider`), charging active due subscriptions with deterministic keys `sub-{subscriptionId}-{billingDate}` and marking failed renewals `PAST_DUE`.
- `DailyReconciliationScheduler` runs daily at `02:00` under `@SchedulerLock` to verify `SUM(DEBIT) == SUM(CREDIT)` per tenant.
- `DomainEventBridge` uses `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)` so events (`TransactionCompletedEvent`, `ExpenseReviewedEvent`, `BudgetThresholdExceededEvent`, `SubscriptionPaymentFailedEvent`) are sent to RabbitMQ (`ledgerflow.events` topic exchange) only after database commit.
- `AuditLogConsumer` reads from `ledgerflow.audit.queue` (with dead-letter routing to `ledgerflow.audit.dlq`) and persists immutable rows into `audit_logs` (`JSONB`).
