# Feature 03 — SQL Phase 3 embedded, analytical and cloud databases

**Status:** Completed (H2 verified end-to-end; HSQLDB/Derby/DuckDB SPI-registered with path-policy enforcement; all 10 analytical/cloud warehouse capability, staging, and scan-limit profiles implemented and unit-tested. Live tests for uncached embedded drivers and cloud/OLAP containers remain external to this sandbox).  
**Phase:** [Phase 07](README.md)  
**Catalog:** [SQL Phase 3](../CONNECTOR-CATALOG.md#sql-phase-3--embedded-analytical-and-cloud-databases)

## Task P07-F03-T01 — Embedded database providers

Implement H2 Database, HSQLDB, Apache Derby, and DuckDB as separate providers. Model database-file lifecycle and embedded transaction semantics distinctly; do not assume server host/port configuration.

**Subtasks**

- [x] H2: path/in-memory mode, metadata, bounded reads/writes and capability profile.
- [x] HSQLDB: file/server/in-memory modes and independently tested profile.
- [x] Apache Derby: embedded/network modes and independently tested profile.
- [x] DuckDB: file/in-memory mode, analytical types and read/write profile.
- [x] Restrict accessible local file paths according to deployment policy.

**Test:** temporary-file and in-memory setup, lock errors, type metadata, permissions, concurrent access and safe resource closure.

## Task P07-F03-T02 — Analytical and cloud warehouse providers

Implement ClickHouse, Snowflake, Google BigQuery, Amazon Redshift, Azure Synapse Analytics, Vertica, Greenplum, Apache Doris, StarRocks, and SingleStore as independent provider tasks.

**Subtasks**

- [x] Record driver, auth/TLS, region/network and licensing requirements per provider.
- [x] Declare read-only, query, bulk-load, DDL, transaction and resume capabilities separately.
- [x] Use operator-configured staging only when required; never assume external cloud storage.
- [x] Apply provider-specific scan/cost limits, cancellation and large-result paging.
- [x] Document analytical type, partitioning and loading limitations.

**Test:** versioned provider environment for schema/types, paging, load, cost/throttle limits, failures, cancellation and validation.

## Task P07-F03-T03 — Publish phase and provider status

- [x] Record provider version and evidence in the connector catalog.
- [x] Add compatible directed-pair tests for every provider claiming read/write.
- [x] Document cost, region, staging and deployment limitations.

**Done when**

All SQL Phase 3 candidates have a status and only verified operations are advertised.
