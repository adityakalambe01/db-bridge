# Feature 02 — Core SQL and MongoDB providers

**Status:** Not started  
**Phase:** [Phase 02](README.md)  
**Provider list:** [Coverage catalog](../CONNECTOR-CATALOG.md)

## Task P02-F02-T01 — PostgreSQL provider

**Implementation**

- Use PostgreSQL JDBC and provider-owned catalog queries for namespaces, tables, columns, keys, indexes, constraints and defaults.
- Support prepared, bounded reads/writes; use safe identifier quoting; stream large values.
- Preserve native types and vendor metadata even if the target cannot represent them.

**Subtasks**

- [ ] Add runtime dependency and connection config validation.
- [ ] Implement connection test, discovery, reader, writer, and resource lifecycle.
- [ ] Declare transaction, paging, DDL, and checkpoint capabilities only when implemented.

**Test**

- Extend `ConnectorProviderContractTest` with the PostgreSQL Testcontainers fixture and run its connection, discovery, bounded read/write, typed-error, and cleanup checks.
- Test composite keys, arrays, JSONB, identity columns, numeric precision, timezone, LOBs, reserved names, permissions and interruption using supported PostgreSQL containers.

## Task P02-F02-T02 — MySQL and SQLite providers

**Implementation**

- MySQL: use Connector/J, implement catalog/type metadata and dialect behavior; define unsigned, date, generated column, charset, and SQL mode policies.
- SQLite: use SQLite JDBC; validate file access mode/path, dynamic typing, rowid identity, foreign-key pragma and busy retry behavior.

**Subtasks**

- [ ] Add drivers and connection lifecycle.
- [ ] Implement discovery, bounded reader/writer and explicit capabilities.
- [ ] Keep dialect identifiers and value parameterization separate.

**Test**

- Add separate shared contract-fixture tests for MySQL and SQLite; do not treat one dialect's passing contract as evidence for the other.
- MySQL: test collations/Unicode, unsigned values, reserved names, duplicate keys, transactions and permission failures.
- SQLite: test temporary/in-memory DB, path rejection, dynamic types, locked database, foreign keys, and batch commit behavior.

## Task P02-F02-T03 — MongoDB provider

**Implementation**

- Use maintained MongoDB Java driver; discover databases/collections/indexes and read with bounded cursors.
- Represent BSON values, nested documents, arrays, ObjectId, Decimal128, binary, explicit null, and missing fields distinctly.
- Make field profiling sample/full-scan configurable and report scan completeness; samples cannot be represented as exhaustive schema.
- Implement bounded bulk writes with per-document failure reporting.

**Subtasks**

- [ ] Validate auth/TLS and timeouts.
- [ ] Define collection and index metadata mapping.
- [ ] Add cursor cancellation/closure and write concern policy.

**Test**

- Extend `ConnectorProviderContractTest` with MongoDB container operations and run connection, discovery, bounded cursor/read/write, typed-error, and cleanup checks.
- Test heterogeneous documents, missing/null, nested arrays, BSON types, large documents, partial bulk failure, permission and network interruption.

## Done when

Each provider passes connection, discovery, bounded read/write, provider contract and security-redaction tests. Passing here does not yet mean source-target migration support.
