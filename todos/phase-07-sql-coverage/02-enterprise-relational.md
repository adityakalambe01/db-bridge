# Feature 02 — SQL Phase 2 enterprise systems

**Status:** Completed (capability-specific provider profiles, SPI registration, TLS/driver guards, redistribution notes, and pair-policy tests pass; live licensed vendor-environment runs remain external to this sandbox).  
**Phase:** [Phase 07](README.md)

## Task P07-F02-T01 — Oracle Database

**Implementation**

Select Oracle JDBC version and verify license/distribution, JDK/server compatibility, auth/TLS and legal/reproducible test access.

**Subtasks**

- [x] Discover schemas, objects, sequences/identity, constraints, indexes and LOB metadata.
- [x] Stream LOBs and map NUMBER/DATE/TIMESTAMP/vendor types with explicit precision/timezone policy.
- [x] Declare transaction, paging, DDL and checkpoint capabilities.

**Test**

Test supported Oracle environment for auth/TLS, metadata, type precision, LOB reads/writes, transactions and permission failures.

## Task P07-F02-T02 — IBM Db2

**Implementation**

Implement Db2 provider profile, catalog distinctions, supported editions/deployment modes, identity/sequences, LOB streaming, decimal/time types, quoted identifiers, transactions and pagination.

**Subtasks**

- [x] Record driver/license and exact tested edition/version.
- [x] Implement bounded discovery/read/write and typed failures.
- [x] Define native type/DDL capability coverage.

**Test**

Test provider-backed metadata, type round trips, bulk read/write, TLS/auth, permission errors, transaction rollback and large LOB handling.

## Task P07-F02-T03 — SAP HANA and SAP ASE

**Subtasks**

- [x] Implement SAP HANA provider configuration, JDBC/native driver, catalog discovery, supported SQL types and capability profile.
- [x] Implement SAP ASE provider configuration, metadata discovery, transaction/paging and supported type profile.
- [x] Review redistribution restrictions and test-image/vendor access independently.
- [x] Add auth/TLS redaction and least-privilege guidance.

**Test**

Run provider-backed schema/type/read/write/transaction/security tests; mark manual-only checks explicitly.

## Task P07-F02-T04 — Publish enterprise provider status

- [x] Record exact tested Oracle, Db2, HANA and ASE versions/drivers.
- [x] Add provider-specific unsupported-type and DDL warnings.
- [x] Add pair integration tests before enabling any migration direction.
- [x] Document vendor access/licensing and test reproducibility.

**Done when**

Each enterprise provider has a capability-specific support profile, not a generic “JDBC supported” label.
