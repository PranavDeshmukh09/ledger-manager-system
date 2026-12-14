# Ledger Manager System six-chunk build roadmap

Execute the six chunks sequentially and verify compilation before starting the next chunk.

## Chunk 1: Infrastructure, base config, and database schema

Modules: root, `ledgerflow-common`, `ledgerflow-app`

Deliverables:
- Root and module `pom.xml` files targeting Java 21 and Spring Boot 3.4.13
- `docker-compose.yml` for PostgreSQL 16, Redis 7, and RabbitMQ 3
- `application.yml` with `ddl-auto=validate`, Flyway, `%X{correlationId}` logging, and Actuator endpoints
- `com.ledgerflow.common`: `BaseEntity`, `ApiResponse<T>`, `CorrelationIdFilter`, domain exceptions, `GlobalExceptionHandler` returning RFC 7807 `ProblemDetail`
- `V1__init_schema.sql`: `tenants`, `users`, `accounts`, `ledger_entries`, `expenses`, `subscription_plans`, `subscriptions`, `audit_logs`, and `shedlock`

Verification gate:
- `mvn clean compile` passes across all modules.
- When Docker is running, the application boots and Flyway applies `V1__init_schema.sql`.

## Chunk 2: Multi-tenancy and role-based security

Module: `ledgerflow-security`

Deliverables:
- `Tenant` entity, repository, and `POST /api/v1/auth/register-tenant` creating a tenant, initial `ADMIN` user, and default treasury account in one transaction
- `User` entity with indexed `tenant_id`, per-tenant unique email, BCrypt password hash, and `Role` (`ADMIN`, `MANAGER`, `MEMBER`)
- Stateless JWT authentication (`JwtService`, `JwtAuthenticationFilter`, `SecurityConfig` with `@EnableMethodSecurity`)
- `TenantContext` (`ThreadLocal<UUID>`) populated in `JwtAuthenticationFilter` and cleared in a `finally` block
- `POST /api/v1/auth/login` and `POST /api/v1/users` (`ADMIN` only)

Verification gate:
- Cross-tenant resource access returns `403` or `404`.
- `MEMBER` access to `ADMIN` endpoints returns `403`.

## Chunk 3: Double-entry ledger engine and idempotency

Module: `ledgerflow-ledger`

Deliverables:
- `Account` and `LedgerEntry` entities using `BigDecimal` (internal scale 4, `RoundingMode.HALF_EVEN`)
- `IdempotencyService` backed by Redis (`StringRedisTemplate`) storing SHA-256 request hashes and serialized responses for 24 hours on `POST /api/v1/transactions/transfer` and `POST /api/v1/transactions/deposit`
- `LedgerService` creating paired `DEBIT` and `CREDIT` entries sharing a `transactionGroupId` with `@Version` optimistic locking and retry handling
- `GET /api/v1/accounts/{accountId}/entries` paginated statement scoped to `TenantContext`

Verification gate:
- Concurrent transfers on the same account prevent negative balances.
- Replayed `Idempotency-Key` with the same payload returns the cached response; changed payload returns `409 Conflict`.

## Chunk 4: FinTech spend controls and expense approval workflow

Module: `ledgerflow-billing` (`com.ledgerflow.expense`)

Deliverables:
- `Expense` entity with statuses `PENDING_APPROVAL`, `APPROVED`, `REJECTED`, `SETTLED`
- `POST /api/v1/expenses`: auto-approves and settles via `LedgerService` when amount is at or below `tenant.autoApprovalLimit`, otherwise saves as `PENDING_APPROVAL`
- `POST /api/v1/expenses/{expenseId}/review` (`ADMIN` or `MANAGER` only) to approve and settle or reject with a reason
- Monthly spend cap checks per account emitting `BudgetThresholdExceededEvent` at 80% and 100%

Verification gate:
- Expenses above the limit remain unsettled until approved by a `MANAGER` or `ADMIN`.

## Chunk 5: Distributed recurring billing and event-driven audit trail

Modules: `ledgerflow-billing` (`com.ledgerflow.subscription`), `ledgerflow-audit` (`com.ledgerflow.event`)

Deliverables:
- `SubscriptionPlan` and `UserSubscription` (`MONTHLY`, `ANNUAL`; `ACTIVE`, `PAST_DUE`, `CANCELLED`)
- ShedLock JDBC configuration (`@EnableSchedulerLock`) and hourly `RecurringBillingScheduler` using deterministic idempotency keys (`sub-{id}-{date}`)
- RabbitMQ topic exchange (`ledgerflow.events`), `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)`, and `AuditLogConsumer` persisting rows into `audit_logs`

Verification gate:
- Scheduled job charges due subscriptions once across instances.
- Events publish only after database commit and persist to `audit_logs`.

## Chunk 6: Reconciliation engine, Testcontainers, and documentation

Module: `ledgerflow-app`

Deliverables:
- Daily `ReconciliationService` verifying `SUM(CREDIT) == SUM(DEBIT)` per tenant and `GET /api/v1/admin/reconciliation` (`ADMIN` only)
- Testcontainers integration tests for PostgreSQL, Redis, and RabbitMQ covering tenant isolation, optimistic locking concurrency, idempotency replay, expense approval, and audit log persistence
- OpenAPI configuration (`OpenApiConfig`) with JWT Bearer auth scheme at `/swagger-ui.html`

Verification gate:
- `mvn test` passes all unit and Testcontainers integration tests.
