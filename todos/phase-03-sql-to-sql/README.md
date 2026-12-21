# Phase 03 — Canonical engine and SQL-to-SQL

**Status:** Ready for CI verification (`P03-F01` and `P03-F02` complete; `P03-F03` docs and `PostgresMigrationHistoryIntegrationTest` added, pending live PostgreSQL run in CI). Detailed SQL migration work is split into feature files.

## 01. What we will do

Create the canonical relational schema, dialect-aware conversion, streaming orchestration, and tested PostgreSQL/MySQL/SQLite migration pairs.

## 02. How to implement it

Keep schema and type conversion in engine; use connector-specific dialects and parameterized writes. Stream data in bounded batches, require target conflict/DDL policies, and report losses before execution.

## 03. Why this is needed

SQL engines differ in types, identity generation, defaults, indexes, constraints and transaction semantics. Generic copying risks corruption and data loss.

## 04. Architecture

```mermaid
flowchart LR
    Source[SQL source] --> Reader[Bounded reader]
    Reader --> Canonical[Canonical schema/records]
    Canonical --> Converter[Dialect conversion]
    Converter --> Writer[Parameterized writer]
    Writer --> Target[SQL target]
    Target --> Validate[Validation/report]
```

## 05. Plan to build

1. Implement schema and loss-aware conversion.
2. Implement DDL planning, safe streaming, checkpoints and idempotency.
3. Run all directed initial SQL pairs and validate results.
4. Add preview/dry-run and expose through clients.

## 06. Feature files and task hierarchy

| Feature | Detailed TODOs |
|---|---|
| Canonical relational schema and dialect/type conversion | [01-schema-and-conversion.md](01-schema-and-conversion.md) |
| Streaming executor, pair migrations, dry run and validation | [02-executor-and-sql-pairs.md](02-executor-and-sql-pairs.md) |
| Metadata persistence, migration history, duration and progress estimates | [03-metadata-history-and-estimates.md](03-metadata-history-and-estimates.md) |

Each feature file contains tasks and subtasks; do not close this phase based only on compiling DDL code.

## 07. Testing

Test type matrices, precision/timezone/binary/null cases, identifiers, cyclic foreign keys, large datasets and dry-run no-write guarantees. Run all six directed initial SQL pairs in containers plus interruption/retry/resume tests.

## 08. Deployment

Set bounded batch, memory, connection, concurrency and job time limits. Run engine in backend/worker runtime with connector-specific connection pool limits.

## Work in every project folder

| Folder | Phase 03 responsibility |
|---|---|
| `backend/` | Persisted migration lifecycle and preview/start/status/cancel API. |
| `cli/` | SQL migration validate/preview/run/status/report commands. |
| `docs/` | Dialect conversion, warnings and tested pair guides. |
| `engine/` | Canonical schema, dialects, streaming executor and validation. |
| `frontend/` | SQL wizard, mapping, preview and live status from API. |
| `desktop/` | Same supported workflow through API/shared UI. |
| `todos/` | Track each directed pair and acceptance test evidence. |

## Exit criteria

Every initial SQL pair migrates and validates end-to-end with bounded memory and explicit conversion warnings.
