# Roadmap

InnoDareDevil DB Bridge is developed across ten progressive areas, documented in detail under [`docs/`](docs/docs/intro/introduction.mdx).

1. **Platform foundation and secure architecture** — Modular monorepo (`engine/`, `backend/`, `frontend/`, `cli/`, `desktop/`), Flyway metadata schema, account bootstrap, and Electron preload security.
2. **Connector SDK and core database connectivity** — Unified connector contract, capability declarations, secret redaction, connection discovery, and core SQL/NoSQL connectors.
3. **Canonical engine and SQL-to-SQL** — Canonical schema representation, type conversion, dependency ordering, streaming batch execution, metadata history, and timing estimates.
4. **SQL-to-NoSQL** — Document mapping specs, relationship embedding/referencing, deterministic IDs, bulk writers, and validation reports.
5. **NoSQL-to-SQL** — Document shape profiling, type inference lattice, normalization planner, and relational loading.
6. **NoSQL-to-NoSQL** — Document copy previews, cross-family envelopes, and pair compatibility planning.
7. **SQL connector coverage expansion** — Open relational, enterprise relational, analytics/warehouse profiles, and generic JDBC boundaries.
8. **NoSQL connector coverage expansion** — Document, key-value, wide-column, search, graph, time-series, multi-model, and vector profiles.
9. **Web, CLI, and Electron product clients** — Full Next.js dashboard workflows, Picocli CLI commands, and hardened Electron desktop shell.
10. **Production hardening and releases** — Hardened `docker-compose.prod.yml`, TLS/HTTPS enforcement, credential key rotation, rate limiting, destination allowlists, backups, and operations runbook.

The connector catalog is intentionally extensible. New databases enter through the connector SDK, capability profile, and container-backed integration tests. See [`docs/docs/databases/connector-roadmap.mdx`](docs/docs/databases/connector-roadmap.mdx) for details.
