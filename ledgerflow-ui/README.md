# Ledger Manager System Operations Console

React, TypeScript, and Vite frontend for the Ledger Manager System multi-tenant ledger backend.

## Stack

- React 19 and TypeScript 7
- Vite 8 with dev proxy (`/api` and `/actuator` forwarded to `http://localhost:8080`)
- `lucide-react` vector icons (`1.5px` stroke width)

## Scripts

```bash
npm install
npm run dev      # http://localhost:5173
npm run build    # tsc -b && vite build
npm run lint     # oxlint
```

## Views

- Authentication: organization registration (`POST /api/v1/auth/register-tenant`) and sign-in (`POST /api/v1/auth/login`)
- Accounts and ledger: account creation, idempotent deposits and transfers, and paginated double-entry statements
- Expenses: submission, auto-settled vs. pending approval status, and manager/admin approval or rejection
- Subscriptions: billing plans, subscriber enrollments, and cancellation
- Team and RBAC: tenant user listing and `ADMIN` user/wallet provisioning
- Audit and reconciliation: `ADMIN` debit/credit reconciliation summary and RabbitMQ audit log viewer
