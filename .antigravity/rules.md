# Ledger Manager System Engineering Standards
1. Phased execution: Never generate multiple chunks at once. Complete the active chunk, ensure clean compilation, and stop for review.
2. Financial precision: Always use `java.math.BigDecimal` (scale 4 internal, `RoundingMode.HALF_EVEN`). Never use `double` or `float` for money.
3. Strict multi-tenancy: Every tenant-scoped entity must have a non-null indexed `tenant_id`. Always filter queries via `TenantContext`.
4. Clean code: Write self-documenting Java 21 code without redundant inline comments. Use RFC 7807 `ProblemDetail` for all error responses.
5. Prose and UI discipline: Follow `rule.md` for all documentation, comments, and frontend code.
