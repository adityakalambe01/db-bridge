# Feature 02 — Commercial and enterprise relational systems

**Status:** Not started  
**Phase:** [Phase 07](README.md)

## Task P07-F02-T01 — Vendor, license and test access review

**Implementation**

Evaluate Microsoft SQL Server, Oracle, IBM Db2, SAP HANA, SAP ASE/Sybase ASE, Teradata, Vertica, Informix, Actian Ingres and OpenEdge. For each, record driver license, supported JDK, authentication/TLS options, supported versions and whether CI can legally/reliably run the server.

**Subtasks**

- [ ] Confirm driver redistribution and container/image terms.
- [ ] Identify available CI integration environment or mark test as manual.
- [ ] Define source/target operation subset and version support.

**Test**

Have legal/maintainer review for redistribution-sensitive dependencies. CI must label manual checks as unverified, not green.

## Task P07-F02-T02 — Implement approved provider profiles

**Implementation**

Build provider-specific SQL metadata/type/DDL profiles and parameterized read/write. Handle identity/sequences, catalog/schema distinctions, LOB streaming, decimal/time types, quoted identifiers, transaction, paging, and least-privilege errors.

**Subtasks**

- [ ] Add connector/provider module and config validator.
- [ ] Implement discovery and capability declarations.
- [ ] Add credentials/TLS handling without secret logging.
- [ ] Add schema conversion warnings for vendor-only types/constraints.

**Test**

Run vendor-backed tests where available for catalog metadata, type round trips, bulk read/write, auth/TLS, permissions, transaction rollback, large LOB, retry and cancellation.

## Task P07-F02-T03 — Publish supported profiles

**Subtasks**

- [ ] Add exact verified driver/server versions and limitations to catalog.
- [ ] Add migration pair tests for each approved target/source combination.
- [ ] Mark unsupported features and manual tests plainly.
- [ ] Add config examples with placeholders only.

**Done when**

The connector advertises each capability only when corresponding provider tests and a reproducible installation path exist.
