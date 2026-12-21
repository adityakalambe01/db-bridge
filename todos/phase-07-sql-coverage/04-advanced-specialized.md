# Feature 04 — SQL Phase 4 advanced and specialized databases

**Status:** Completed (all 15 SQL Phase 4 specialized API-surface, licensing, and capability profiles implemented and unit-tested in `Phase4SpecializedProfilesTest`; live provider containers and vendor environments remain external to this sandbox).  
**Phase:** [Phase 07](README.md)  
**Catalog:** [SQL Phase 4](../CONNECTOR-CATALOG.md#sql-phase-4--advanced-and-specialized-databases)

## Task P07-F04-T01 — Implement provider profiles independently

Create separate provider tasks for Informix, Teradata, NuoDB, VoltDB, Google Spanner, Vitess, Apache Pinot, Apache Druid, MonetDB, Exasol, TimescaleDB, QuestDB, InfluxDB, Apache IoTDB, and TDengine.

**Subtasks**

- [x] Informix: confirm current driver/license and test environment; map native types, catalog metadata and transaction behavior.
- [x] Teradata: verify driver/edition access, large-result paging, bulk loading and workload controls.
- [x] NuoDB: establish supported version/driver availability and document testability blockers.
- [x] VoltDB: model in-memory/partitioned procedures and supported SQL operations; do not infer general JDBC writes.
- [x] Google Spanner: define dialect/edition/region profile, key/commit-timestamp semantics and API limits.
- [x] Vitess: identify MySQL-compatible sharding/routing behavior and test topology; expose topology restrictions.
- [x] Apache Pinot: distinguish query/read capabilities from ingestion; report write-only or read-only surfaces honestly.
- [x] Apache Druid: model SQL/ingestion task APIs, paging, segment behavior and operational limits.
- [x] MonetDB and Exasol: independently verify drivers, type catalog, bulk loading and transactions.
- [x] TimescaleDB: add a PostgreSQL extension profile for hypertables/retention; do not duplicate PostgreSQL provider.
- [x] QuestDB and InfluxDB: separate SQL endpoint from native time-series APIs and preserve precision/retention semantics.
- [x] Apache IoTDB and TDengine: model time-series schema, timestamp precision, partitions, retention and native write behavior.

## Task P07-F04-T02 — Capability and migration evidence

- [x] Define connection, discovery, bounded read/write, DDL, transactions, checkpoints and validation individually.
- [x] Add version-specific contract and provider integration tests, with manual-only evidence labelled.
- [x] Add only semantically compatible directed migration pairs, with typed loss warnings.
- [x] Record tested versions, driver/license, deployment requirements and unsupported operations.

**Done when**

Every SQL Phase 4 candidate has an explicit status; compatibility is not inferred from a wire protocol or JDBC driver.
