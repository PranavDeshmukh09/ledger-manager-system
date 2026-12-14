# Testing guide

## Backend unit and slice tests

Run all module unit tests from the repository root (`ledgerflow-parent`):

```bash
mvn clean test
```

If using Eclipse IDE, select `ledgerflow-parent` > `Run As > Maven build...` with goals `clean test`.

| Module | Test classes | Scope |
| :--- | :--- | :--- |
| `ledgerflow-common` | `CorrelationIdFilterTest`, `GlobalExceptionHandlerTest` | Correlation ID MDC lifecycle, RFC 7807 `ProblemDetail` mapping |
| `ledgerflow-security` | `JwtServiceTest`, `TenantContextTest`, `TenantOnboardingServiceTest`, `UserServiceTest`, `UserControllerSecurityTest` | JWT signing/tamper detection, `ThreadLocal` isolation, onboarding, `@WebMvcTest` RBAC |
| `ledgerflow-ledger` | `MoneyUtilsTest`, `IdempotencyServiceTest`, `LedgerAtomicExecutorTest`, `LedgerServiceTest` | Scale-4 `HALF_EVEN` math, Redis SHA-256 replay/conflict, double-entry balancing, `@Version` retries |
| `ledgerflow-billing` | `ExpenseServiceTest`, `ExpenseControllerSecurityTest`, `SubscriptionBillingServiceTest` | Auto-approval vs. pending flow, 80%/100% spend caps, RBAC, recurring billing and `PAST_DUE` handling |
| `ledgerflow-audit` | `DomainEventBridgeTest`, `AuditLogConsumerTest` | RabbitMQ event publishing and `AuditLog` persistence |
| `ledgerflow-app` | `ReconciliationServiceTest`, `LedgerFlowIntegrationTest` | Reconciliation checks and full Testcontainers suite |

## Testcontainers integration tests

[LedgerFlowIntegrationTest.java](../ledgerflow-app/src/test/java/com/ledgerflow/LedgerFlowIntegrationTest.java) uses `@Testcontainers(disabledWithoutDocker = true)` with PostgreSQL 16, Redis 7, and RabbitMQ 3 containers.

When Docker is stopped, JUnit skips those 3 tests. When Docker is running, `mvn test` executes:
1. Cross-tenant account isolation (`404` on foreign tenant ID).
2. Concurrent wallet transfers via `ExecutorService` + `CountDownLatch` (no negative balance) and `Idempotency-Key` replay / `409 Conflict`.
3. Expense auto-approval vs. manager review, `403` enforcement for `MEMBER`, asynchronous RabbitMQ `audit_logs` persistence, and `GET /api/v1/admin/reconciliation`.

## Frontend build and lint

```bash
cd ledgerflow-ui
npm run build
npm run lint
```
