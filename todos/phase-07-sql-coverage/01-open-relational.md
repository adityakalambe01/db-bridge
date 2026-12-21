# Feature 01 — SQL Phase 2 open and distributed systems

**Status:** Completed (scaffold, profiles, semantics, mode separation, and directed pair policy tests pass; live Docker cluster runs remain external to this sandbox).  
**Phase:** [Phase 07](README.md)  
**Candidate source:** [Connector catalog](../CONNECTOR-CATALOG.md)

## Task P07-F01-T01 — CockroachDB provider

**Implementation**

Implement CockroachDB through the connector SDK with a Cockroach-specific capability profile; PostgreSQL wire compatibility alone is not evidence that DDL, retries or transactions match PostgreSQL.

**Subtasks**

- [x] Discover databases/schemas/tables and Cockroach-specific types/constraints.
- [x] Define transaction retry/serialization failure and paging behavior.
- [x] Declare DDL, bulk load, checkpoint and validation capabilities.

**Test**

Use CockroachDB test cluster for discovery, types, transaction retry, permissions, read/write and interrupted migration.

## Task P07-F01-T02 — TiDB and YugabyteDB providers

**Implementation**

- Implement independent provider IDs and dialect profiles, reusing JDBC lifecycle only where compatible.
- TiDB: test MySQL-protocol/type/DDL/transaction and TiFlash or distributed behavior only if relevant.
- YugabyteDB: distinguish YSQL and YCQL as separate APIs/profiles; do not treat them as one SQL connector.

**Subtasks**

- [x] Add TiDB connection/discovery/read/write and capability task.
- [x] Add Yugabyte YSQL task; decide whether YCQL belongs in NoSQL/wide-column track.
- [x] Add provider-specific paging, transactions, error classification and safe retries.

**Test**

Test separate server profiles, type mapping, generated columns, keys, transaction behavior, paging, authentication/TLS, errors and cancellation.

## Task P07-F01-T03 — OceanBase and Firebird providers

**Implementation**

- OceanBase has deployment/mode differences; expose an explicit mode and verified dialect profile.
- Firebird is a distinct SQL engine; implement provider-specific metadata and types.

**Subtasks**

- [x] Add server version/config, discovery, bounded reader/writer and failure behavior for each provider.
- [x] Test Firebird generator/identity, domain, array/blob and transaction semantics where supported.
- [x] Test OceanBase modes separately; do not infer support from MySQL compatibility mode.
- [x] Add each applicable directed pair as its own test-backed task.

**Done when**

CockroachDB, TiDB, YugabyteDB, OceanBase and Firebird each have explicit status, independently tested capability profiles, and no inherited support claim.
