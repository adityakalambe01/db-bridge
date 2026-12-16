# Feature 04 — SQL Phase 4 advanced and specialized databases

**Status:** Not started  
**Phase:** [Phase 07](README.md)  
**Catalog:** [SQL Phase 4](../CONNECTOR-CATALOG.md#sql-phase-4--advanced-and-specialized-databases)

## Task P07-F04-T01 — Implement provider profiles independently

Create separate provider tasks for Informix, Teradata, NuoDB, VoltDB, Google Spanner, Vitess, Apache Pinot, Apache Druid, MonetDB, Exasol, TimescaleDB, QuestDB, InfluxDB, Apache IoTDB, and TDengine.

**Subtasks**

- [ ] Informix: confirm current driver/license and test environment; map native types, catalog metadata and transaction behavior.
- [ ] Teradata: verify driver/edition access, large-result paging, bulk loading and workload controls.
- [ ] NuoDB: establish supported version/driver availability and document testability blockers.
- [ ] VoltDB: model in-memory/partitioned procedures and supported SQL operations; do not infer general JDBC writes.
- [ ] Google Spanner: define dialect/edition/region profile, key/commit-timestamp semantics and API limits.
- [ ] Vitess: identify MySQL-compatible sharding/routing behavior and test topology; expose topology restrictions.
- [ ] Apache Pinot: distinguish query/read capabilities from ingestion; report write-only or read-only surfaces honestly.
- [ ] Apache Druid: model SQL/ingestion task APIs, paging, segment behavior and operational limits.
- [ ] MonetDB and Exasol: independently verify drivers, type catalog, bulk loading and transactions.
- [ ] TimescaleDB: add a PostgreSQL extension profile for hypertables/retention; do not duplicate PostgreSQL provider.
- [ ] QuestDB and InfluxDB: separate SQL endpoint from native time-series APIs and preserve precision/retention semantics.
- [ ] Apache IoTDB and TDengine: model time-series schema, timestamp precision, partitions, retention and native write behavior.

## Task P07-F04-T02 — Capability and migration evidence

- [ ] Define connection, discovery, bounded read/write, DDL, transactions, checkpoints and validation individually.
- [ ] Add version-specific contract and provider integration tests, with manual-only evidence labelled.
- [ ] Add only semantically compatible directed migration pairs, with typed loss warnings.
- [ ] Record tested versions, driver/license, deployment requirements and unsupported operations.

**Done when**

Every SQL Phase 4 candidate has an explicit status; compatibility is not inferred from a wire protocol or JDBC driver.
