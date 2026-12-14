# Ledger Manager System: Distributed Multi-Tenant Expense and Subscription Engine

Ledger Manager System is a multi-tenant FinTech ledger, corporate expense approval, and recurring subscription billing backend written in Java 21 and Spring Boot 3.4, paired with a React TypeScript operations console.

## Architecture overview

```text
+-----------------------------------------------------------------------------+
|                    Clients: ledgerflow-ui (:5173) / REST                    |
+--------------------------------------+--------------------------------------+
                                       |  Authorization: Bearer <JWT>
                                       |  X-Correlation-ID, Idempotency-Key
                                       v
+-----------------------------------------------------------------------------+
|  Filter Chain: CorrelationIdFilter -> JwtAuthenticationFilter (TenantCtx)   |
+--------------------------------------+--------------------------------------+
                                       |
         +-----------------------------+-----------------------------+
         |                             |                             |
         v                             v                             v
+------------------+        +--------------------+        +-------------------+
| tenant / user    |        | ledger             |        | expense /         |
| Onboarding, RBAC |        | Double-Entry,      |        | subscription      |
| (ADMIN/MGR/MEM)  |        | @Version Optimistic|        | Spend Caps,       |
+--------+---------+        +---------+----------+        | ShedLock Billing  |
         |                            |                   +---------+---------+
         |                            |                             |
         |                            v                             |
         |                  +--------------------+                  |
         |                  | Redis 7            |                  |
         |                  | SHA-256 Idempotency|                  |
         |                  +--------------------+                  |
         |                                                          |
         +----------------------------+-----------------------------+
                                      |
                                      v
                        +---------------------------+
                        | PostgreSQL 16 (Flyway V1) |
                        | accounts, ledger_entries, |
                        | expenses, shedlock,       |
                        | audit_logs (JSONB)        |
                        +-------------+-------------+
                                      |  AFTER_COMMIT
                                      v
                        +---------------------------+
                        | RabbitMQ 3                |
                        | ledgerflow.events ->      |
                        | ledgerflow.audit.queue    |
                        +---------------------------+
```

## Module layout

| Module | Packages / Stack | Responsibility |
| :--- | :--- | :--- |
| `ledgerflow-common` | `com.ledgerflow.common` | `BaseEntity`, `ApiResponse<T>`, `CorrelationIdFilter`, `GlobalExceptionHandler` (`ProblemDetail`), domain exceptions and events |
| `ledgerflow-security` | `com.ledgerflow.tenant`, `com.ledgerflow.user`, `com.ledgerflow.security` | `Tenant`, `User`, `Role`, `TenantContext`, JWT filter, onboarding, auth and user endpoints |
| `ledgerflow-ledger` | `com.ledgerflow.ledger` | `Account`, `LedgerEntry` (`DEBIT`/`CREDIT`), `LedgerService`, Redis `IdempotencyService` |
| `ledgerflow-billing` | `com.ledgerflow.expense`, `com.ledgerflow.subscription` | Expense approval workflow, monthly spend caps, `SubscriptionPlan`, `UserSubscription`, ShedLock billing scheduler |
| `ledgerflow-audit` | `com.ledgerflow.event` | RabbitMQ topic exchange, `@TransactionalEventListener` bridge, `AuditLogConsumer`, `audit_logs` endpoints |
| `ledgerflow-app` | `com.ledgerflow`, `com.ledgerflow.config`, `com.ledgerflow.reconciliation` | Application entrypoint, OpenAPI config, `ReconciliationService`, `application.yml`, Flyway SQL, Testcontainers suite |
| `ledgerflow-ui` | React 19, TypeScript, Vite 8, `lucide-react` | Operations console for accounts, transfers, expenses, subscriptions, RBAC, audit logs, and reconciliation |

## Double-entry accounting model

Every monetary movement creates two `ledger_entries` rows sharing a single `transaction_group_id`:
- A `DEBIT` row on the source account reducing its balance.
- A `CREDIT` row on the destination account increasing its balance.
- External deposits debit a per-tenant `EXTERNAL_FUNDING` contra-account and credit the target account so `SUM(DEBIT) == SUM(CREDIT)` holds across all tenant entries.
- All monetary values use `java.math.BigDecimal` with scale `4`, `RoundingMode.HALF_EVEN`, and `NUMERIC(19, 4)` columns in PostgreSQL.
- Concurrent account updates use JPA `@Version` optimistic locking with retry handling, while external transfers and deposits require an `Idempotency-Key` header cached in Redis for 24 hours.

## Local setup

### 1. Start infrastructure

```bash
docker compose up -d
```

- PostgreSQL 16: `localhost:5433` (database `ledgerflow`, user `ledgerflow`)
- Redis 7: `localhost:6379`
- RabbitMQ 3: `localhost:5672` (management UI at `http://localhost:15672`)

### 2. Build and run tests

From Maven CLI (or Eclipse `Run As > Maven build...`):

```bash
mvn clean test
```

Integration tests in `LedgerFlowIntegrationTest` use Testcontainers for PostgreSQL, Redis, and RabbitMQ and run automatically when Docker is active.

### 3. Run the backend and UI

Backend (`http://localhost:8080`):

```bash
mvn -pl ledgerflow-app spring-boot:run
```

Operations Console (`http://localhost:5173`):

```bash
cd ledgerflow-ui
npm install
npm run dev
```

Interactive OpenAPI documentation is available at `http://localhost:8080/swagger-ui.html` and health status at `http://localhost:8080/actuator/health`.

## Documentation index

- [ARCHITECTURE.md](docs/ARCHITECTURE.md): Module graph, multi-tenancy, optimistic locking, idempotency, ShedLock, and RabbitMQ audit flow
- [API_REFERENCE.md](docs/API_REFERENCE.md): REST endpoints, RBAC rules, required headers, and RFC 7807 error codes
- [TESTING.md](docs/TESTING.md): Unit, slice, Testcontainers integration, and UI build commands
- [BUILD_CHUNKS.md](docs/BUILD_CHUNKS.md): Six-chunk engineering roadmap
- [CONTRIBUTING.md](CONTRIBUTING.md): Prerequisites, coding standards, and verification gates
- [ledgerflow-ui/README.md](ledgerflow-ui/README.md): Frontend setup and views
