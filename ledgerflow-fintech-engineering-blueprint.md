# LedgerFlow — FinTech Engineering Blueprint

**Multi-Tenant Double-Entry Expense & Subscription Engine | Java 21 & Spring Boot 3.4**

---

## 1. Project Overview & Enterprise Tech Stack

**LedgerFlow** is a production-grade, multi-tenant FinTech ledger, corporate expense approval, and recurring subscription billing platform. It is engineered to demonstrate core Java backend competencies—double-entry accounting integrity, optimistic concurrency control, idempotent payment APIs, distributed job locking, and event-driven audit logging.

* **Core Runtime & Framework:** Java 21, Spring Boot 3.4.x, Spring Security 6 (Stateless JWT + RBAC), Spring Data JPA
* **Persistence & Migrations:** PostgreSQL 16 with Flyway versioned migrations (`spring.jpa.hibernate.ddl-auto=validate`)
* **Caching & Async Messaging:** Redis 7 (SHA-256 idempotency keys & rate limiting) + RabbitMQ 3 (post-commit audit & alert events)
* **Distributed Scheduling & Concurrency:** Spring `@Scheduled` + ShedLock (JDBC lock provider) + JPA `@Version` optimistic locking
* **Observability, Docs & Testing:** Spring Boot Actuator, SLF4J MDC Correlation IDs, OpenAPI/Swagger UI, JUnit 5, Mockito, Testcontainers

---

## 2. Clean Domain-Aligned Package Architecture

```text
src/main/java/com/ledgerflow
├── config/          # Security, OpenAPI, Redis, RabbitMQ, ShedLock, Async configs
├── common/          # GlobalExceptionHandler (ProblemDetail), ApiResponse, CorrelationIdFilter, BaseEntity
├── tenant/          # Multi-tenancy ThreadLocal context, Tenant entity, organizational onboarding
├── user/            # User entity, Role enum (ADMIN, MANAGER, MEMBER), AuthController, JwtService
├── ledger/          # Account, LedgerEntry (DEBIT/CREDIT), LedgerService, IdempotencyService
├── expense/         # Expense workflow, auto-approval thresholds, budget spend caps
├── subscription/    # SubscriptionPlan, UserSubscription, RecurringBillingScheduler (ShedLock)
└── event/           # Domain events, TransactionalEventListener, RabbitMQ AuditLogConsumer
```

---

## 3. Six-Chunk Incremental Development Roadmap

Execute the build sequentially using **Antigravity**. Verify compilation and run each chunk's verification gate before moving to the next prompt.

| Chunk | Milestone | Key Deliverables | Verification Gate |
| :--- | :--- | :--- | :--- |
| **Chunk 1** | **Infrastructure & Schema** | `pom.xml`, `docker-compose.yml`, `application.yml`, `V1__init_schema.sql`, `CorrelationIdFilter`, `GlobalExceptionHandler` | `docker-compose up -d` & `mvn clean compile` pass; Flyway applies V1 schema |
| **Chunk 2** | **Multi-Tenancy & Auth** | `Tenant`, `User`, `Role` (`ADMIN`, `MANAGER`, `MEMBER`), JWT filter, `TenantContext`, onboarding & login APIs | Register tenant/user, receive JWT, verify cross-tenant access returns `403`/`404` |
| **Chunk 3** | **Double-Entry Ledger** | `Account`, `LedgerEntry` (`DEBIT`/`CREDIT`), `BigDecimal` math (`HALF_EVEN`), `@Version` locking, Redis idempotency | Concurrent transfers succeed without race conditions; duplicate keys return cached response |
| **Chunk 4** | **FinTech Spend Controls** | Department spend caps, multi-level expense approval workflow (`PENDING` -> `APPROVED`/`REJECTED`), budget alerts | Expenses above threshold block direct debit until `MANAGER`/`ADMIN` approves |
| **Chunk 5** | **Recurring Billing & Audit** | `SubscriptionPlan`, `UserSubscription`, ShedLock hourly billing job, RabbitMQ topic exchange, `AuditLog` consumer | Scheduled job charges due accounts once; RabbitMQ persists immutable audit trail post-commit |
| **Chunk 6** | **Reconciliation & Tests** | Daily reconciliation check (`SUM(DEBIT) == SUM(CREDIT)`), Testcontainers suite, Swagger UI, `README.md` | `mvn test` passes all unit & Testcontainers integration tests; Swagger UI active |

---

## 4. Antigravity Workspace Rules (`.antigravity/rules.md`)

Save the following rules in `.antigravity/rules.md` inside your repository so Antigravity maintains strict FinTech standards across all 6 chunks:

```markdown
# LedgerFlow Engineering Standards
1. Phased Execution: Never generate multiple chunks at once. Complete the active chunk, ensure clean compilation, and stop for review.
2. Financial Precision: Always use java.math.BigDecimal (scale 4 internal, RoundingMode.HALF_EVEN). Never use double or float for money.
3. Strict Multi-Tenancy: Every tenant-scoped entity must have a non-null indexed tenant_id. Always filter queries via TenantContext.
4. Clean Code: Write self-documenting Java 21 code without redundant inline comments. Use RFC 7807 ProblemDetail for all error responses.
```

---

## 5. Chunk-by-Chunk Prompts for Antigravity

### Chunk 1 Prompt: Infrastructure, Base Config & Database Schema

```text
Build Chunk 1 (Infrastructure & Schema) for LedgerFlow, a FinTech multi-tenant double-entry ledger and expense platform in Java 21 + Spring Boot 3.4.x.

Requirements:
1. Create pom.xml with Spring Web, Spring Data JPA, Spring Security, Validation, PostgreSQL, Flyway, Spring Data Redis, Spring AMQP (RabbitMQ), ShedLock (shedlock-spring & shedlock-provider-jdbc-template), jjwt, springdoc-openapi-starter-webmvc-ui, Actuator, Lombok, and Testcontainers (Postgres, Redis, RabbitMQ).
2. Create docker-compose.yml for PostgreSQL 16, Redis 7, and RabbitMQ 3 (with management UI).
3. Configure application.yml with spring.jpa.hibernate.ddl-auto=validate, Flyway enabled, structured logging including %X{correlationId}, and Actuator health/metrics endpoints.
4. Implement com.ledgerflow.common:
   - CorrelationIdFilter (reads/generates X-Correlation-ID header into SLF4J MDC).
   - ApiResponse<T> standard envelope and GlobalExceptionHandler (@ControllerAdvice) mapping validation, optimistic locking, idempotency conflict, and domain exceptions to RFC 7807 ProblemDetail.
   - BaseEntity with UUID id, createdAt, updatedAt, and @Version Long version.
5. Write src/main/resources/db/migration/V1__init_schema.sql defining tables with strict constraints and indexes: tenants, users, accounts (balance NUMERIC(19,4), currency VARCHAR(3)), ledger_entries (entry_type CHECK 'DEBIT' or 'CREDIT', amount NUMERIC(19,4) > 0), expenses, subscriptions, audit_logs, and shedlock.

Follow clean Java 21 standards without redundant inline comments. Stop after creating these files and verify mvn clean compile.
```

### Chunk 2 Prompt: Multi-Tenancy & Role-Based Security

```text
Build Chunk 2 (Multi-Tenancy & Auth) on top of Chunk 1.

Requirements:
1. Implement Tenant entity, repository, and onboarding service (POST /api/v1/auth/register-tenant) that creates a new Tenant, an initial ADMIN user, and a default organizational Treasury Account (USD or INR) inside one @Transactional block.
2. Implement User entity (tenant_id indexed, email unique per tenant, BCrypt password, Role enum: ADMIN, MANAGER, MEMBER).
3. Build stateless JWT authentication (JwtService, JwtAuthenticationFilter, SecurityConfig with @EnableMethodSecurity) embedding userId, tenantId, and role claims.
4. Create TenantContext (ThreadLocal<UUID>) populated in the JWT filter and cleared in a finally block. Ensure all repository queries enforce tenantId scoping so cross-tenant data leakage is impossible.
5. Add endpoints for POST /api/v1/auth/login and POST /api/v1/users (@PreAuthorize("hasRole('ADMIN')") to invite MANAGER/MEMBER users and provision their personal wallet accounts).

Stop after implementation and confirm compilation.
```

### Chunk 3 Prompt: Double-Entry Ledger Engine & Idempotency

```text
Build Chunk 3 (Double-Entry Ledger & Idempotency) on top of Chunk 2.

Requirements:
1. Implement Account and LedgerEntry entities in com.ledgerflow.ledger. All monetary math must use BigDecimal (scale 4 internal, RoundingMode.HALF_EVEN).
2. Create IdempotencyService backed by Redis (StringRedisTemplate):
   - Require Idempotency-Key header on POST /api/v1/transactions/transfer and POST /api/v1/transactions/deposit.
   - Store a SHA-256 hash of the request payload + serialized HTTP response in Redis with a 24-hour TTL.
   - If the key exists with the same payload hash, return the cached response immediately; if payload differs, throw IdempotencyConflictException (409 Conflict).
3. Implement LedgerService:
   - Every transfer atomically creates two LedgerEntry rows sharing a transactionGroupId: one DEBIT on source account and one CREDIT on destination account.
   - Validate sufficient balance (unless account type is TREASURY or EXTERNAL_FUNDING), matching currency, and active status.
   - Use @Version optimistic locking on Account with retry handling for OptimisticLockingFailureException.
4. Add paginated transaction statement endpoint GET /api/v1/accounts/{accountId}/entries scoped to TenantContext.

Stop after implementation and confirm compilation.
```

### Chunk 4 Prompt: FinTech Spend Controls & Expense Approval Workflow

```text
Build Chunk 4 (FinTech Controls & Approvals) on top of Chunk 3.

Requirements:
1. Implement Expense workflow in com.ledgerflow.expense with statuses: PENDING_APPROVAL, APPROVED, REJECTED, SETTLED.
2. Add configurable autoApprovalLimit on Tenant (e.g., 5000.0000).
   - When a MEMBER submits an expense (POST /api/v1/expenses), if amount <= autoApprovalLimit, automatically approve and settle it via LedgerService (debiting employee/department budget account, crediting vendor/clearing account).
   - If amount > autoApprovalLimit, save as PENDING_APPROVAL without moving funds.
3. Implement POST /api/v1/expenses/{expenseId}/review restricted to @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')") to approve (triggering double-entry settlement) or reject with a reason.
4. Enforce monthly spend caps per Account; if an expense pushes monthly spend past 80% or 100%, publish a BudgetThresholdExceededEvent domain event.

Stop after implementation and confirm compilation.
```

### Chunk 5 Prompt: Distributed Recurring Billing & Event-Driven Audit Trail

```text
Build Chunk 5 (Recurring Billing & Audit Events) on top of Chunk 4.

Requirements:
1. Implement SubscriptionPlan and UserSubscription in com.ledgerflow.subscription (billingCycle: MONTHLY, ANNUAL; status: ACTIVE, PAST_DUE, CANCELLED; nextBillingDate).
2. Configure ShedLock (@EnableSchedulerLock) with JdbcTemplateLockProvider and build RecurringBillingScheduler running hourly:
   - Query active subscriptions due for billing across tenants.
   - Execute an idempotent ledger transfer (idempotencyKey = "sub-" + subscriptionId + "-" + billingDate) from subscriber account to tenant revenue account.
   - On success, advance nextBillingDate; on insufficient funds, mark PAST_DUE and publish SubscriptionPaymentFailedEvent.
3. Configure RabbitMQ topic exchange (ledgerflow.events) and queues in com.ledgerflow.event.
   - Use @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT) to publish TransactionCompletedEvent, ExpenseReviewedEvent, BudgetThresholdExceededEvent, and SubscriptionPaymentFailedEvent so events only fire when DB commits succeed.
   - Build an AuditLogConsumer that persists every event into the immutable audit_logs table with correlationId, tenantId, actorId, and JSON payload.

Stop after implementation and confirm compilation.
```

### Chunk 6 Prompt: Reconciliation Engine, Testcontainers & Documentation

```text
Build Chunk 6 (Reconciliation, Integration Tests & Docs) to complete LedgerFlow.

Requirements:
1. Add a scheduled daily reconciliation job (ReconciliationService) per tenant that verifies SUM(CREDIT) == SUM(DEBIT) across all ledger_entries and exposes GET /api/v1/admin/reconciliation (@PreAuthorize("hasRole('ADMIN')")) returning ledger health status and discrepancy count.
2. Write comprehensive integration tests using Testcontainers (PostgreSQL, Redis, RabbitMQ) covering:
   - Tenant isolation (User A in Tenant 1 cannot read or debit Account B in Tenant 2).
   - Concurrent transfers on the same account verifying optimistic locking prevents negative balances.
   - Idempotency key replay returning cached response without duplicate ledger entries.
   - Expense auto-approval vs. manager approval flow and RabbitMQ AuditLog persistence.
3. Configure OpenAPI/Swagger (OpenApiConfig) with JWT Bearer auth scheme so all endpoints can be tested interactively at /swagger-ui.html.
4. Generate a clean README.md with an ASCII architecture diagram, double-entry accounting explanation, setup instructions (docker-compose + mvn spring-boot:run), and end-to-end curl examples.

Run mvn test and confirm all unit and integration tests pass.
```

---

## 6. Resume-Ready Project Bullets

**Project Title:** *LedgerFlow — Distributed Multi-Tenant FinTech Ledger & Billing Engine*

* **Architecture & Security:** Engineered a multi-tenant FinTech REST API using **Java 21, Spring Boot 3.4, and Spring Security (JWT/RBAC)** with strict `ThreadLocal` tenant isolation and OpenAPI documentation.
* **Data Integrity & Concurrency:** Designed a double-entry accounting engine in **PostgreSQL** with **Flyway migrations**, `BigDecimal` precision, JPA optimistic locking (`@Version`), and **Redis** SHA-256 idempotency keys to eliminate race conditions and duplicate charges.
* **Distributed Jobs & Audit Pipeline:** Built a **ShedLock**-synchronized recurring billing scheduler, multi-tier expense approval workflow, and post-commit **RabbitMQ** audit event pipeline, achieving 85%+ integration test coverage via **Testcontainers**.