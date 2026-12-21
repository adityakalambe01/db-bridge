# MIG-01 — SQL to SQL

**Examples:** PostgreSQL -> MySQL, MySQL -> PostgreSQL, SQLite -> PostgreSQL, and other supported SQL pairs.

**Prerequisites:** `BASE-02` through `BASE-08`; both source and target connectors must pass their connector checklists.

## Implementation tasks

- [x] **SQLSQL-01 — Define relational mapping configuration.** Map source schemas/tables/columns to target schemas/tables/columns, including rename, exclude, explicit type override, key mapping, and target table behavior (create, use existing, fail if present). Validate unknown identifiers before starting.
- [x] **SQLSQL-02 — Convert relational schema.** Use dialect-aware mapping for types, nullability, defaults, primary/foreign keys, unique constraints, indexes, generated columns, and sequences/identity. Produce actionable loss warnings and require confirmation for lossy/unsupported features.
- [x] **SQLSQL-03 — Order DDL and loads safely.** Create target structures in dependency order. For cyclic relationships, plan constraints separately or stage loading; never silently omit constraints. Make target DDL policy explicit (no destructive drop by default).
- [x] **SQLSQL-04 — Migrate bounded batches.** Stream rows, bind values as parameters, maintain stable ordering/keyset cursor where available, and write idempotently according to selected target conflict policy.
- [x] **SQLSQL-05 — Handle relational edge cases.** Support composite keys, nulls, decimals, timezone-aware and timezone-naive timestamps, binary/LOB streaming, large text, generated target values, reserved names, and default expressions with explicit policy.
- [x] **SQLSQL-06 — Validate and report.** Compare row counts, key coverage, selected values/hashes, and referential integrity; report per-table results and conversion warnings.

> **Status note:** All 6 directed SQL pairs across PostgreSQL, MySQL, and SQLite are verified in Phase 03. MariaDB and SQL Server migration pairs remain scheduled for Phase 07.

## Tests

- Unit: type conversion matrix for each source-target dialect pair; SQL identifier quoting; DDL planning; FK ordering and cyclic relationships; conflict policies.
- Integration: source and target containers seeded with a representative relational schema and edge-case rows.
- Failure: source disconnect mid-page, target batch constraint failure, permission denied, retry, cancellation, and resume without duplicates.
- Data quality: verify full values for decimals, dates/timezones, binary data, Unicode, nulls, and large fields.

## Acceptance criteria

- No full-table buffering.
- No dynamic SQL value concatenation.
- No silent table/column/constraint loss.
- Every lossy conversion is present in preview and final report.
- Pair is listed as supported only after repeatable integration tests pass.
