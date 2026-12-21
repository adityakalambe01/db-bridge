# Database connector implementation

Each connector task depends on `BASE-02`, `BASE-03`, and `BASE-04`. The shared
reusable connector contract test suite is implemented in the engine test
sources; each provider task must extend and run it against that provider's
supported test database. A successful socket connection alone is not a
completed connector.

## Common per-connector implementation checklist

- [x] Add pinned, compatible driver/client dependency and document its license and runtime requirement.
- [x] Implement connection configuration validation and test connectivity without logging credentials.
- [x] Implement database/namespace and table/collection discovery.
- [x] Implement field/column types, nullability, keys, indexes, constraints, defaults, nested metadata where applicable.
- [x] Implement streaming/cursor reads with bounded memory and deterministic close behavior.
- [x] Implement bounded batch writes, transaction/idempotency behavior, and useful typed errors.
- [x] Declare only verified capabilities.
- [x] Add unit tests, container-backed integration tests, edge cases, and documentation.
- [ ] Run contract suite and at least one source-to-target pair migration test. *(Contract suites pass for all 11 registered providers; pair migration tests pass for PostgreSQL, MySQL, and SQLite. Remaining providers are scheduled in Phases 04–07.)*

## CONN-01 — PostgreSQL

Use PostgreSQL JDBC and database metadata/catalog queries. Keep this connector distinct from the existing PostgreSQL metadata datasource.

Test schema/table discovery, composite primary keys, foreign keys, indexes, generated/identity columns, arrays, JSON/JSONB, numeric precision, timezone-aware values, large objects, keyset paging, prepared inserts/upserts, transaction rollback, and permission errors. Test supported PostgreSQL versions via Testcontainers before publishing a compatibility range.

## CONN-02 — MySQL

Add Connector/J and implement catalog discovery through JDBC metadata plus dialect-specific queries where metadata APIs are insufficient. Handle unsigned numeric types, zero dates (explicit policy), auto-increment, generated columns, indexes, collations, text/blob, timezone behavior, and server pagination.

Test duplicate-key handling, SQL mode differences, reserved identifiers, transaction boundaries, charset/emoji preservation, and least-privilege accounts.

## CONN-03 — SQLite

Add SQLite JDBC. Define file path/URI validation and read-only/open modes; avoid accepting arbitrary filesystem paths from untrusted API users without policy.

Handle SQLite dynamic typing and affinity explicitly, primary-key rowid behavior, foreign-key pragma state, indexes, generated columns, busy/locked retries, and transaction batching.

Test temporary files, in-memory databases where supported, path permissions, busy database errors, and preservation of dynamically typed values.

## CONN-04 — MongoDB

Add the MongoDB Java driver. Implement database/collection listing, index metadata, sampling/configurable field discovery, nested document and array handling, ObjectId, BSON numeric/date/binary types, and cursor-based reads.

For heterogeneous collections, record sampling limits and inference confidence. Never claim discovered schema is exhaustive unless all documents were scanned. Implement ordered/unordered bulk write behavior and duplicate-key error reporting.

Test missing vs explicit null, heterogeneous documents, nested arrays/objects, ObjectId conversions, cursor closure, write concern, batch failures, and large documents.

## CONN-05 — MariaDB

Evaluate MariaDB Java Client vs compatible Connector/J before selecting dependency. Validate wire/protocol and supported dialect behavior independently instead of assuming MySQL compatibility.

Test MariaDB-specific metadata and types, generated columns, transaction behavior, collations, and MySQL interoperability boundaries.

## CONN-06 — SQL Server

Add Microsoft JDBC Driver. Support catalogs/schemas, identity columns, computed columns, unique constraints, indexes, decimal/date/time types, and SQL Server-specific types only where conversions are tested.

Test TLS configuration, schema-qualified/reserved names, pagination, transaction behavior, permission boundaries, and login failures.

## CONN-07 — Redis

Add Lettuce. Model key-value structures instead of inventing relational tables: key pattern/database, value type, TTL, and serialized payload strategy must be configurable and disclosed.

Implement cursor-based SCAN (never unbounded KEYS in production), bounded reads, and destination write semantics. Define explicitly whether TTL and Redis data structures can be preserved or are transformed.

Test Redis string/hash/list/set/zset behavior, TTL, binary payloads, SCAN duplicates/weak consistency, authentication/TLS, and interrupted scans.

## CONN-08 — Oracle

Add Oracle JDBC only after licensing/distribution implications and driver packaging are reviewed. Cover schema/catalog access, quoted identifiers, sequences/identity, NUMBER precision, DATE/TIMESTAMP semantics, LOB streaming, and Oracle-specific types.

Test with supported Oracle test environment; document any integration suite requiring external licensed images or credentials rather than falsely reporting it passed.

## CONN-09 — Cassandra

Add DataStax Java Driver and model keyspaces, tables, partition/clustering keys, TTL, and consistency level. Respect partition-aware query rules; do not perform unrestricted full scans by default.

Test paging state, partition key requirements, consistency errors, TTL handling, and safe retry semantics.

## CONN-10 — CouchDB

Use a maintained HTTP client. Implement authenticated, TLS-verified database and document discovery, pagination through `_changes` or `_all_docs` according to explicitly selected semantics, and bulk write error parsing.

Test pagination, conflict revisions, document IDs, attachments policy, authentication, TLS verification, and rate/error handling.

## CONN-11 — Publish verified compatibility/capability matrix

**Status:** Complete — automated gate implemented in `ConnectorCapabilityMatrixTest` and published at `docs/docs/databases/capability-matrix.mdx`.

Generate or maintain a matrix from connector tests: tested server/client versions, read/write/DDL support, schema coverage, transaction/atomicity guarantees, resumability, and known limitations.

CI should fail if a connector claims a capability without its matching contract/integration test. Documentation must distinguish “connection works” from “migration-ready”.

> **Status summary:** `CONN-01`–`CONN-07`, `CONN-09`, `CONN-10` (plus DynamoDB and Couchbase) are implemented with provider contract and edge-case tests. `CONN-08` (Oracle) remains planned in Phase 07 pending licensing/packaging review.
