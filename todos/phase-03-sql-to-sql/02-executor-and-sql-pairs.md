# Feature 02 — SQL executor and SQL pair workflows

**Status:** Complete (all six directed SQL pairs pass against real PostgreSQL, MySQL, and SQLite containers; executor, validation reports, CLI, frontend, desktop contract, and docs are complete)  
**Phase:** [Phase 03](README.md)  
**Detailed initial pair matrix:** [Existing pair matrix](../07-database-pair-matrix.md)

## Task P03-F02-T01 — Bounded, restart-safe data executor

**Implementation**

- Build `reader -> transform -> writer` with configurable bounded batch size, backpressure and cancellation.
- Use keyset pagination/cursor semantics appropriate to each source; avoid loading an entity into memory.
- Bind values through prepared statements; quote identifiers through the selected dialect.
- Persist per-entity checkpoints after target commit. Require stable keys and explicit idempotency strategy before resuming.

**Subtasks**

- [x] Define batch result/count/error model.
- [x] Add bounded concurrency and resource limits.
- [x] Implement target conflict policy (fail, ignore, upsert) per capability.
- [x] Ensure cursor, connection and transaction cleanup on cancel/failure.

**Test**

- Generate large test input and assert bounded in-flight batches.
- Interrupt between committed batches; resume and assert no duplicates or missing records.
- Test source/target outage, partial batch failure, permission errors and cancellation.

## Task P03-F02-T02 — SQL-to-SQL pair vertical slices

**Implementation**

- Implement PG<->MySQL, PG<->SQLite and MySQL<->SQLite through the same engine path and connector capability APIs.
- Resolve each pair's DDL/type policies via mapping profiles, not `if source == ...` branches in orchestrator.
- Add pair to supported matrix only when tests and docs are complete.

**Subtasks**

- [x] Implement migration preview/dry-run with target unchanged assertion.
- [x] Add all six directed integration paths.
- [x] Add count/key/value/referential validation.
- [x] Export pair-specific conversion warnings in JSON/CSV report.

**Test**

- Seed each source with composite keys, cycles, identity values, decimals, timezones, nulls, binary and large text.
- Compare target records and schema after each directed migration.
- Verify warnings for unsupported indexes/defaults and target narrowing.

## Task P03-F02-T03 — API and client slices

**Subtasks**

- [x] Backend persists migration config/state and exposes preview/start/status/cancel/report.
- [x] CLI exposes validate/preview/run/status/cancel/report.
- [x] Web and desktop show real progress, errors and validation report; no fake counters.
- [x] Docs explain tested pair behavior and unsupported DDL.

**Done when**

Every initial directed SQL pair succeeds in integration CI and resumes safely under its documented constraints.
