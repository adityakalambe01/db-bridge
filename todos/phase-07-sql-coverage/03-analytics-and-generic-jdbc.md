# Feature 03 — SQL Phase 3 embedded, analytical and cloud databases

**Status:** Not started  
**Phase:** [Phase 07](README.md)  
**Catalog:** [SQL Phase 3](../CONNECTOR-CATALOG.md#sql-phase-3--embedded-analytical-and-cloud-databases)

## Task P07-F03-T01 — Embedded database providers

Implement H2 Database, HSQLDB, Apache Derby, and DuckDB as separate providers. Model database-file lifecycle and embedded transaction semantics distinctly; do not assume server host/port configuration.

**Subtasks**

- [ ] H2: path/in-memory mode, metadata, bounded reads/writes and capability profile.
- [ ] HSQLDB: file/server/in-memory modes and independently tested profile.
- [ ] Apache Derby: embedded/network modes and independently tested profile.
- [ ] DuckDB: file/in-memory mode, analytical types and read/write profile.
- [ ] Restrict accessible local file paths according to deployment policy.

**Test:** temporary-file and in-memory setup, lock errors, type metadata, permissions, concurrent access and safe resource closure.

## Task P07-F03-T02 — Analytical and cloud warehouse providers

Implement ClickHouse, Snowflake, Google BigQuery, Amazon Redshift, Azure Synapse Analytics, Vertica, Greenplum, Apache Doris, StarRocks, and SingleStore as independent provider tasks.

**Subtasks**

- [ ] Record driver, auth/TLS, region/network and licensing requirements per provider.
- [ ] Declare read-only, query, bulk-load, DDL, transaction and resume capabilities separately.
- [ ] Use operator-configured staging only when required; never assume external cloud storage.
- [ ] Apply provider-specific scan/cost limits, cancellation and large-result paging.
- [ ] Document analytical type, partitioning and loading limitations.

**Test:** versioned provider environment for schema/types, paging, load, cost/throttle limits, failures, cancellation and validation.

## Task P07-F03-T03 — Publish phase and provider status

- [ ] Record provider version and evidence in the connector catalog.
- [ ] Add compatible directed-pair tests for every provider claiming read/write.
- [ ] Document cost, region, staging and deployment limitations.

**Done when**

All SQL Phase 3 candidates have a status and only verified operations are advertised.
