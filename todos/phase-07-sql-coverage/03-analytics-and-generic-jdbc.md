# Feature 03 — Analytics, warehouses and generic JDBC

**Status:** Not started  
**Phase:** [Phase 07](README.md)

## Task P07-F03-T01 — Evaluate analytical and warehouse candidates

**Subtasks**

- [ ] Evaluate Snowflake, BigQuery, Redshift, Databricks SQL, Azure Synapse.
- [ ] Evaluate ClickHouse, Trino, Presto, HiveServer2, Impala, Druid SQL, Doris, StarRocks, Firebolt, MotherDuck and QuestDB.
- [ ] Record costs, cloud region/network, service accounts, staging/bulk-load and native driver requirements.

## Task P07-F03-T02 — Implement read/write capability profiles

**Implementation**

Do not treat query engines and warehouses as ordinary OLTP databases. Declare read-only where appropriate; separate SQL query access, bulk load, DDL, transactions, update/delete, and resumability. Use parameterized query execution and provider-owned identifier quoting.

**Subtasks**

- [ ] Implement only verified provider operations.
- [ ] Define staged ingestion where target mandates object storage; require operator-configured storage and never assume external cloud.
- [ ] Enforce job cost/scan/time limits and cancellation.

**Test**

Test query pagination, null/types, auth/TLS, load staging, partial failure, query cost guards, cancellation and report accuracy on provider environment.

## Task P07-F03-T03 — Generic JDBC fallback

**Implementation**

Allow explicit JDBC URL/driver only for trusted self-host deployments. Provide limited connection and user-configured read/write query support. Do not generate DDL, infer dialect behavior, or promise safe resume for unknown vendors.

**Subtasks**

- [ ] Apply allowlist policy for driver class/JDBC URL and prevent unsafe driver loading.
- [ ] Limit credentials, query time, result size, memory, and privileges.
- [ ] Require named compatibility profile to enable DDL/type conversion or resume.
- [ ] Return unsupported capability explanations in UI/CLI/API.

**Test**

Use an unknown JDBC driver fixture to verify no implied DDL/pair support; test malicious URL/driver restrictions and query timeout.

**Done when**

Every analytical provider's capabilities and costs are visible, and generic JDBC never implies universal SQL compatibility.
