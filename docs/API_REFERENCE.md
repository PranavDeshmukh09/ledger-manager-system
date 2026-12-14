# Ledger Manager System API reference

All responses wrap successful payloads in `ApiResponse<T>` (`success`, `data`, `timestamp`, `correlationId`). Errors return RFC 7807 `ProblemDetail` JSON with `errorCode`, `timestamp`, and `correlationId`.

## Authentication and onboarding

| Method | Path | Access | Notes |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/v1/auth/register-tenant` | Public | Creates tenant, `ADMIN` user, and `TREASURY` account in one transaction |
| `POST` | `/api/v1/auth/login` | Public | Authenticates `(tenantSlug, email, password)` and returns JWT |

## Users and RBAC

| Method | Path | Access | Notes |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/v1/users` | `ADMIN` | Creates a user and provisions their `WALLET` account |
| `GET` | `/api/v1/users` | `ADMIN`, `MANAGER` | Lists users inside the active tenant |
| `GET` | `/api/v1/users/me` | Authenticated | Returns the authenticated user profile |
| `GET` | `/api/v1/users/{userId}` | `ADMIN`, `MANAGER` | Fetches a user scoped to the active tenant |

## Accounts and ledger transactions

| Method | Path | Access | Notes |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/v1/accounts` | `ADMIN`, `MANAGER` | Creates a `DEPARTMENT_BUDGET`, `VENDOR_CLEARING`, `WALLET`, `REVENUE`, or `TREASURY` account |
| `GET` | `/api/v1/accounts` | Authenticated | Lists accounts for the active tenant |
| `GET` | `/api/v1/accounts/{accountId}` | Authenticated | Fetches account details scoped to tenant |
| `GET` | `/api/v1/accounts/{accountId}/entries` | Authenticated | Paginated `ledger_entries` statement ordered by `createdAt` descending |
| `POST` | `/api/v1/transactions/deposit` | Authenticated | Requires `Idempotency-Key` header; debits `EXTERNAL_FUNDING` and credits target |
| `POST` | `/api/v1/transactions/transfer` | Authenticated | Requires `Idempotency-Key` header; posts paired `DEBIT` and `CREDIT` rows |

## Expenses and spend controls

| Method | Path | Access | Notes |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/v1/expenses` | Authenticated | Auto-settles at or below `tenant.autoApprovalLimit`; holds higher amounts as `PENDING_APPROVAL` |
| `POST` | `/api/v1/expenses/{expenseId}/review` | `ADMIN`, `MANAGER` | Approves (triggers ledger settlement) or rejects with a required reason |
| `GET` | `/api/v1/expenses` | Authenticated | Paginated tenant expenses |
| `GET` | `/api/v1/expenses/{expenseId}` | Authenticated | Single expense scoped to tenant |

## Subscriptions

| Method | Path | Access | Notes |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/v1/subscriptions/plans` | `ADMIN`, `MANAGER` | Creates a `MONTHLY` or `ANNUAL` plan |
| `GET` | `/api/v1/subscriptions/plans` | Authenticated | Lists tenant plans |
| `POST` | `/api/v1/subscriptions` | `ADMIN`, `MANAGER` | Enrolls subscriber and revenue accounts into a plan |
| `GET` | `/api/v1/subscriptions` | Authenticated | Lists tenant subscriptions |
| `POST` | `/api/v1/subscriptions/{subscriptionId}/cancel` | `ADMIN`, `MANAGER` | Sets status to `CANCELLED` |

## Audit, reconciliation, and operations

| Method | Path | Access | Notes |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/audit-logs` | `ADMIN`, `MANAGER` | Paginated immutable audit log records |
| `GET` | `/api/v1/admin/reconciliation` | `ADMIN` | Returns per-currency debit/credit totals and `discrepancyCount` |
| `GET` | `/actuator/health` | Public | Application health endpoint |
| `GET` | `/swagger-ui.html` | Public | Interactive OpenAPI documentation |

## Common error codes

| HTTP status | `errorCode` | Trigger |
| :--- | :--- | :--- |
| `400` | `validation_failed` | Bean validation failure (`errors` map lists invalid fields) |
| `400` | `missing_idempotency_key` | Missing or blank `Idempotency-Key` header |
| `401` | `unauthorized` / `invalid_credentials` | Missing/invalid JWT or bad login credentials |
| `403` | `access_denied` / `tenant_access_denied` | Insufficient role or missing tenant context |
| `404` | `resource_not_found` | Record missing or belongs to another tenant |
| `409` | `idempotency_conflict` / `optimistic_lock_conflict` / `conflict` | Reused key with altered payload, concurrent `@Version` conflict, or duplicate slug/email |
| `422` | `insufficient_funds` / `monthly_spend_cap_exceeded` | Wallet balance too low or monthly cap exceeded |
