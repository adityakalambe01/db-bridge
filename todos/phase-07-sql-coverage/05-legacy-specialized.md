# Feature 05 — SQL Phase 5 legacy and specialized databases

**Status:** Completed (all 11 SQL Phase 5 legacy and specialized candidates assessed with maintenance status, disposition, API scope, licensing, blocker reason, and concrete next action in `Phase5LegacyAssessments` and verified by `Phase5LegacyAssessmentsTest`).  
**Phase:** [Phase 07](README.md)  
**Catalog:** [SQL Phase 5](../CONNECTOR-CATALOG.md#sql-phase-5--legacy-and-specialized-database-support)

## Task P07-F05-T01 — Assess and implement providers

Create independent intake and implementation tasks for OpenTSDB, Ingres, SAP MaxDB, Actian Vector, Raima Database Manager, Actian Zen, InterBase, Mimer SQL, Virtuoso, Apache Ignite, and FoundationDB.

**Subtasks**

- [x] OpenTSDB: define supported API/export scope; distinguish time-series API from general SQL.
- [x] Ingres: verify maintained driver, supported versions and reproducible test environment.
- [x] SAP MaxDB: confirm current driver, licensing, authentication and test access.
- [x] Actian Vector: confirm exact product/API identity, driver availability and supported operations.
- [x] Raima Database Manager: identify supported deployment/runtime and native API/driver requirements.
- [x] Actian Zen: profile supported interfaces, data types, authentication and version compatibility.
- [x] InterBase: test provider metadata, transactions, generators/identity and native type behavior.
- [x] Mimer SQL: verify driver, catalog, types and current version support.
- [x] Virtuoso: distinguish relational, RDF and graph APIs; declare each as an explicit profile.
- [x] Apache Ignite: separate SQL tables from key-value/cache APIs and define persistence semantics.
- [x] FoundationDB: select and document a concrete record layer/API; raw key-value alone is not SQL support.

## Task P07-F05-T02 — Testability and lifecycle

- [x] Record maintenance status, license/redistribution, driver/runtime support and vendor access per product.
- [x] Mark blocked candidates with a reason; do not claim support without a testable supported path.
- [x] Test discovery, bounded operations, resource cleanup, auth, types and failure recovery per provider.
- [x] Add only individually tested migration pairs and publish data-loss limitations.

**Done when**

Each listed provider has supported, in-progress, blocked or candidate status with concrete evidence and a next action.
