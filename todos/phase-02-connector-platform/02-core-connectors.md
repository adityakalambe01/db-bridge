# Feature 02 — Core SQL and MongoDB providers

**Status:** Complete
**Phase:** [Phase 02](README.md)  
**Provider list:** [Coverage catalog](../CONNECTOR-CATALOG.md)

## Task P02-F02-T01 — PostgreSQL provider

**Status:** Complete

**Implementation**

- Use PostgreSQL JDBC and provider-owned catalog queries for namespaces, tables, columns, keys, indexes, constraints and defaults.
- Support prepared, bounded reads/writes; use safe identifier quoting; expose `bytea` as a closeable stream and enforce byte limits during consumption.
- Reject writer records with missing or unmapped fields; validate SSL boolean and mode options explicitly.
- Preserve native types and vendor metadata even if the target cannot represent them.

**Subtasks**

- [x] Add runtime dependency and connection config validation.
- [x] Implement connection test, discovery, reader, writer, and resource lifecycle.
- [x] Declare transaction, paging, DDL, and checkpoint capabilities only when implemented.
- [x] Test stream consumption/byte caps, startup cancellation cleanup, malformed SSL options, and writer field mismatches.

**Test**

- [x] Run connection, discovery, bounded read/write, typed-error, and cleanup contracts with PostgreSQL Testcontainers.
- [x] Verify composite keys, arrays, JSONB, identity columns, numeric precision, timezone, LOBs, reserved names, permissions and interruption.
- [x] Pass provider, streaming, config, cancellation, and edge-case suites against PostgreSQL 15, 16, 17, 18, and 19 (23 tests per version; no skips).

## Task P02-F02-T02 — MySQL and SQLite providers
**Status:** MySQL and SQLite provider contracts and edge cases verified; other Phase 02 providers remain open

**Implementation**

- MySQL: use Connector/J, implement catalog/type metadata and dialect behavior; define unsigned, date, generated column, charset, and SQL mode policies.
- SQLite: use SQLite JDBC; validate file access mode/path, dynamic typing, rowid identity, foreign-key pragma and busy retry behavior.

**Subtasks**
- [x] Add MySQL and SQLite drivers and connection lifecycle.
- [x] Implement discovery, bounded reader/writer and explicit capabilities.
- [x] Keep dialect identifiers and value parameterization separate.

SQLite provider progress:
- [x] Add SQLite JDBC and validated file/in-memory configuration.
- [x] Implement discovery, bounded reader/writer, busy timeout and explicit capabilities.
- [x] Add shared provider contract and dynamic-value read tests.
- [x] Test in-memory connections, foreign-key pragma enforcement, locked-database retry errors, and batch commit behavior.
- [x] Verify SQLite provider contract and edge-case tests.

MySQL provider progress:
- [x] Add MySQL Connector/J and validated host, port, database, secret, and TLS-mode settings.
- [x] Implement catalog/type discovery, bounded cursor reads, transactional parameterized writes, and explicit capabilities.
- [x] Preserve unsigned, generated-column, collation, native-type, and SQL-mode behavior metadata without coercion.
- [x] Verify MySQL contract, Unicode/reserved identifier writes, duplicate-key errors, maximum unsigned values, permission classification, and MySQL 8.4 metadata through Testcontainers.

**Test**

- [x] Add separate shared contract-fixture tests for MySQL and SQLite; do not treat one dialect's passing contract as evidence for the other.
- [x] MySQL: test collations/Unicode, unsigned values, reserved names, duplicate keys, transactions and permission failures.
- SQLite: test temporary/in-memory DB, path rejection, dynamic types, locked database, foreign keys, and batch commit behavior.

## Task P02-F02-T03 — MongoDB provider

**Implementation**

- Use maintained MongoDB Java driver; discover databases/collections/indexes and read with bounded cursors.
- Represent BSON values, nested documents, arrays, ObjectId, Decimal128, binary, explicit null, and missing fields distinctly.
- Make field profiling sample/full-scan configurable and report scan completeness; samples cannot be represented as exhaustive schema.
- Implement bounded bulk writes with per-document failure reporting.
- Support only acknowledged and majority write concerns so write failures remain observable; report top-level profiling scope explicitly.
- TLS uses the configured CA file for server verification; mutual TLS client certificates are not currently supported.

**Subtasks**

- [x] Validate auth/TLS and timeouts.
- [x] Define collection and index metadata mapping.
- [x] Add cursor cancellation/closure and write concern policy.

**Test**

- [x] Extend `ConnectorProviderContractTest` with MongoDB container operations and run connection, discovery, bounded cursor/read/write, typed-error, and cleanup checks.
- [x] Test heterogeneous documents, missing/null, nested arrays, BSON types, large BSON limit, partial bulk failure, permission and network interruption.
- [x] Run compatibility contracts against MongoDB 6.0, 7.0 and 8.0 container lines.
- Field profiling currently describes top-level BSON fields only; nested documents and arrays remain intact in values but are not recursively profiled.
- CI integration coverage includes authenticated read-only authorization failures, TLS with a generated trusted certificate, network interruption, partial unordered bulk failure, a 15 MiB BSON round-trip, and explicit rejection above MongoDB's 16 MiB BSON document limit.

## Done when

Each provider passes connection, discovery, bounded read/write, provider contract and security-redaction tests. Passing here does not yet mean source-target migration support.
