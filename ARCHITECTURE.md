# Architecture

## Design goals

- Keep migration and connector logic independent of Spring Web, Next.js, CLI, and Electron.
- Support SQL and NoSQL systems through an explicit connector contract and declared capabilities.
- Stream records in bounded batches with checkpoints and validation reports.
- Preserve source metadata and report unsupported or lossy conversions explicitly.
- Encrypt saved credentials at rest and never expose them to browser/Electron renderers or logs.

## Modules

### Engine (`engine/`)

Framework-independent Java library containing:

- canonical relational and non-relational schema models
- connector SDK, registry, lifecycle, and capability declarations
- SQL and NoSQL connectors and coverage profiles
- pair compatibility planners (`sql-to-sql`, `sql-to-nosql`, `nosql-to-sql`, `nosql-to-nosql`)
- streaming batch executors, checkpoints, conflict policies, and validation reports

### Backend (`backend/`)

Spring Boot REST API providing:

- authentication, account bootstrap (`DBBRIDGE_BOOTSTRAP_MODE`), and RBAC
- encrypted connection profile storage (`DBBRIDGE_CREDENTIAL_KEY` / `DBBRIDGE_CREDENTIAL_PREVIOUS_KEY`)
- Flyway-managed internal PostgreSQL metadata and migration history
- REST endpoints for catalog, compatibility, connections, discovery, migrations, timing, and SSE job events
- HTTPS validation, CORS, trusted reverse-proxy headers, rate limiting, and destination allowlisting (`DBBRIDGE_DESTINATION_ALLOWLIST`)

### Frontend (`frontend/`)

Next.js dashboard providing:

- connection management and endpoint testing
- schema discovery and snapshot inspection
- migration wizard with mapping and relationship previews
- live job monitoring, timing breakdowns, history, and retention controls
- SQL/NoSQL coverage catalogs, reports, and account settings

Uses `NEXT_PUBLIC_API_BASE_URL` for browser-facing API origin/CSP, `DBBRIDGE_API_BASE_URL` for server-side `/api/v1/*` proxying, and `NEXT_PUBLIC_TEST_MODE` to show test-mode UI cues.

### CLI (`cli/`)

Picocli command-line client (`dbbridge`) that interacts with the engine and backend API using `DBBRIDGE_USERNAME`, `DBBRIDGE_PASSWORD`, and optional `DBBRIDGE_CLI_JAR`. All error messages are passed through secret redaction.

### Desktop (`desktop/`)

Electron desktop shell acting strictly as a client of the web/backend services. It enforces context isolation, sandboxing, disabled Node integration, and a narrow allowlisted preload bridge. Configure local targets with `DB_BRIDGE_DESKTOP_URL` and `DB_BRIDGE_API_URL`.

## Connector contract

Connectors explicitly declare capabilities and implement:

- connection testing
- schema discovery
- bounded data reading
- bounded data writing
- database-specific metadata conversion and quoting

New databases enter through the connector SDK, capability profile, catalog registration, and container-backed integration tests. See [`docs/docs/databases/overview.mdx`](docs/docs/databases/overview.mdx) and [`docs/docs/development/adding-connectors.mdx`](docs/docs/development/adding-connectors.mdx).

## Data model and execution

The canonical schema preserves tables/collections, columns/fields, nested structures, keys, indexes, constraints, defaults, relationships, and provider metadata. Conversion warnings and loss assessments are surfaced before execution.

Migration jobs stream source batches, transform records, write target batches, persist checkpoints, and emit progress and validation events so jobs can be inspected and resumed safely.
