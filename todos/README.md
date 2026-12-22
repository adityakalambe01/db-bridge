# DB Bridge — Master project tracker

This is the single progress index for the full DB Bridge project. Each phase folder has a parent `README.md` linking multiple feature/task documents. The child documents break work into **Feature → Task → Subtask checklist**, with implementation and test details.

> **Scope note:** “All SQL and NoSQL databases” is an extensible coverage goal, not a finite promise. The catalog tracks major database products and families; new products can be added through the connector SDK. A connector or migration pair is supported only after its own capabilities and end-to-end tests pass.

For multi-contributor sequencing and parallel work, see [dependent_features.md](dependent_features.md). The complete prioritized SQL/NoSQL lists are in [CONNECTOR-CATALOG.md](CONNECTOR-CATALOG.md).

## Status key

- `[ ]` Not started
- `[~]` In progress
- `[x]` Implemented and acceptance tests pass
- `[!]` Blocked; record the reason

## Existing baseline

- `[x]` Spring Boot backend scaffold and initial test.
- `[x]` Next.js frontend scaffold and initial lint/build.
- `[x]` Docker Compose with backend, frontend, PostgreSQL metadata service.
- `[x]` Docusaurus docs application and initial technical documentation.
- `[x]` GitHub Actions CI runs Maven, frontend, docs, PostgreSQL integration, source, and desktop checks, including successful PostgreSQL bootstrap and Linux Electron launch smoke jobs. Compose deployment smoke validation is intentionally omitted.
- `[ ]` Migration engine, working connectors, operational CLI/Electron clients, and migration workflows are not implemented. Account bootstrap and web settings foundations exist; desktop settings use the preload API.

The root `.env.example` is exclusively for the Docker Compose deployment (internal metadata PostgreSQL, service ports, and the planned encryption key). Customer source/target connection strings and credentials are entered through the web/desktop application after connection management is implemented.

## Phases

| Status | Phase | Focus |
|---|---|---|
| [x] | [Phase 01 — Platform foundation and secure architecture](phase-01-foundation/README.md) | Buildable modules, boundaries, short-file rule, security baseline, Electron scaffold |
| [x] | [Phase 02 — Connector SDK and core database connectivity](phase-02-connector-platform/README.md) | SDK, registry, core SQL/NoSQL MVP providers, contract and edge-case suites, and connection/discovery flows are verified; migration pairs remain disabled until Phases 03–06 |
| [x] | [Phase 03 — Canonical engine and SQL-to-SQL](phase-03-sql-to-sql/README.md) | Relational schema conversion, bounded reads/writes, SQL pair migration |
| [x] | [Phase 04 — SQL-to-NoSQL](phase-04-sql-to-nosql/README.md) | Table-to-document/key mapping, relationship and embedding policies |
| [x] | [Phase 05 — NoSQL-to-SQL](phase-05-nosql-to-sql/README.md) | Heterogeneous discovery, inference, normalization, loss-aware loading |
| [x] | [Phase 06 — NoSQL-to-NoSQL](phase-06-nosql-to-nosql/README.md) | Document/key-value migration and NoSQL model preservation |
| [~] | [Phase 07 — SQL connector coverage expansion](phase-07-sql-coverage/README.md) | H2 embedded verified; Phase 2–5 profiles, scaffolds, generic JDBC boundary, pair planner done; live Docker/vendor tests pending |
| [x] | [Phase 08 — NoSQL connector coverage expansion](phase-08-nosql-coverage/README.md) | Phase 2–7 & vector backlog profiles, native semantics, validators, pair planner, API/CLI/web/desktop, and docs done; live Docker/vendor runs external |
| [~] | [Phase 09 — Web, CLI, and Electron product clients](phase-09-product-clients/README.md) | Web 9/9, CLI 17/17, Electron 9/9 pass; live 3-client E2E pair parity & OS signing pending |
| [~] | [Phase 10 — Production hardening and releases](phase-10-production/README.md) | Clean prod Compose stack, PostgreSQL 17 backup/restore & Flyway drills pass; external CVE/pen-test/signing (`SEC-006`) pending |

## Project-wide completion rules

1. Follow phase order and prerequisites; do not wire a UI to a fake migration response.
2. Every phase plans work for `backend/`, `cli/`, `docs/`, `engine/`, `frontend/`, `desktop/`, and `todos/`.
3. Keep every hand-written code/source file to **250 lines or fewer**, including tests; see root [`AGENTS.md`](../AGENTS.md).
4. Test implementations against actual databases. A successful connection test is not a migration connector.
5. Add migrations for each applicable SQL/NoSQL pair to the pair test matrix; test only semantically valid pairs and document exclusions.
6. Never silently discard source fields, records, constraints, or database-specific behavior. Surface warnings and require a user policy for lossy conversions.
7. Update this tracker only when the phase README's acceptance criteria pass.

## Detailed technical notes

Earlier focused design notes remain available while phases are built:

- [Foundation and engine notes](01-foundation-and-engine.md)
- [Initial connector notes](02-connectors.md)
- [SQL-to-SQL notes](03-sql-to-sql.md)
- [SQL-to-NoSQL notes](04-sql-to-nosql.md)
- [NoSQL-to-SQL notes](05-nosql-to-sql.md)
- [NoSQL-to-NoSQL notes](06-nosql-to-nosql.md)
- [Initial database-pair matrix](07-database-pair-matrix.md)
- [Platform/security notes](08-platform-security-and-delivery.md)
- [Connector coverage catalog](CONNECTOR-CATALOG.md)
