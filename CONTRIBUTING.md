# Contributing to Ledger Manager System

## Prerequisites

- Java 21+ (tested with release target `21` on JDK 26, Lombok `1.18.48`, Byte Buddy `1.18.17`)
- Maven 3.9+ (or Eclipse m2e embedded Maven)
- Docker Desktop for PostgreSQL 16, Redis 7, RabbitMQ 3, and Testcontainers
- Node.js 20+ and npm for `ledgerflow-ui`

## Engineering standards

1. Monetary amounts use `java.math.BigDecimal` with internal scale `4` (`RoundingMode.HALF_EVEN`) and `NUMERIC(19, 4)` database columns.
2. Every tenant-owned entity stores a non-null indexed `tenant_id` and filters queries via `TenantContext`.
3. Error responses use RFC 7807 `ProblemDetail` via `GlobalExceptionHandler` and `SecurityExceptionHandler`.
4. Database schema changes go in Flyway migrations under `ledgerflow-app/src/main/resources/db/migration/` (`spring.jpa.hibernate.ddl-auto=validate`).
5. Documentation and UI changes follow [rule.md](rule.md).

## Verification before commit

```bash
mvn clean test
cd ledgerflow-ui && npm run build && npm run lint
```
