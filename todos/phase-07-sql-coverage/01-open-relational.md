# Feature 01 — Open-source and compatible relational systems

**Status:** Not started  
**Phase:** [Phase 07](README.md)  
**Candidate source:** [Connector catalog](../CONNECTOR-CATALOG.md)

## Task P07-F01-T01 — Intake and provider prioritization

**Implementation**

Score each candidate by user demand, stable maintained driver, license, CI/test-image availability, protocol compatibility, SQL dialect difference, and operational risk. Record selected server/client versions and release tier.

**Subtasks**

- [ ] Evaluate CockroachDB, YugabyteDB, TiDB, Citus, Greenplum, Percona Server.
- [ ] Evaluate Firebird, H2, HSQLDB, Apache Derby, DuckDB, MonetDB, VoltDB and SingleStore.
- [ ] Track each candidate as supported, in progress, blocked, candidate, or out of scope with reason.

**Test**

Review decision records and driver/licenses; no provider enters supported status without a runnable provider test plan.

## Task P07-F01-T02 — Implement each approved provider

**Implementation**

- Reuse generic JDBC connection/read lifecycle only where tested; implement provider-specific metadata, type catalog, paging, transaction and DDL profile.
- Do not assume PostgreSQL wire/API compatibility proves PostgreSQL semantics.
- Isolate optional driver dependencies where possible and declare true capability subsets.

**Subtasks**

- [ ] Implement config, connection test, discovery, bounded reader/writer, and resource close.
- [ ] Add dialect tests for identifiers, types, generated keys, constraints and defaults.
- [ ] Add CI integration image or document manual vendor verification.

**Test**

Provider contract suite plus actual server tests for version, auth/TLS, metadata, read/write, pagination, transaction behavior, errors and cancellation.

## Task P07-F01-T03 — Add SQL migration pairs

**Subtasks**

- [ ] Add directed pairs only when source/target capabilities intersect safely.
- [ ] Add type conversion and data fixtures for every advertised pair.
- [ ] Test restart, validation, unsupported DDL and lossy value behavior.
- [ ] Update pair matrix and user documentation.

**Done when**

Every provider is independently evidenced; compatibility families are not marked supported by inheritance.
