# InnoDareDevil DB Bridge

**Connect. Transform. Migrate. Validate.**

InnoDareDevil DB Bridge is an open-source, self-hostable database migration platform under Apache License 2.0. It helps you connect to SQL and NoSQL databases, discover schemas, preview and plan migrations, move data in bounded streaming batches, inspect validation reports, and track job history from a **Web dashboard**, **CLI**, or **Electron desktop app**.

**Website:** [innodaredevil.com](https://innodaredevil.com/)

## What is included

- **Migration Engine (`engine/`)** — Framework-independent Java library with canonical schema models, connector SDK, SQL/NoSQL connectors, compatibility planners, transformation pipelines, streaming execution, checkpoints, and validation reports.
- **Backend API (`backend/`)** — Spring Boot REST API with Flyway-managed PostgreSQL metadata, encrypted credential storage, account bootstrap and roles, rate limiting, CORS, HTTPS enforcement, destination allowlisting, and SSE job events.
- **Web Dashboard (`frontend/`)** — Next.js UI for connections, schema discovery, migration wizard, mapping/relationship previews, live job timing, history & retention controls, SQL/NoSQL coverage catalogs, reports, and account settings.
- **CLI Client (`cli/`)** — Picocli command-line client (`dbbridge`) for version checks, connector catalogs, pair compatibility checks, SQL/NoSQL profiles, connection tests, schema inspection, validation reports, and migrations.
- **Desktop Shell (`desktop/`)** — Electron desktop shell with context isolation, sandboxing, disabled Node integration, and a narrow allowlisted preload bridge.
- **Documentation (`docs/`)** — Docusaurus documentation site covering setup, architecture, databases, migrations, API, CLI, security, deployment, and troubleshooting.

## Repository layout

```text
engine/     Framework-independent migration engine & database connectors
backend/    Spring Boot REST API, security, metadata persistence, Flyway migrations
frontend/   Next.js web dashboard
cli/        Picocli command-line client
desktop/    Electron desktop shell
docs/       Docusaurus user & developer documentation
scripts/    Repository verification, backup/restore, and helper scripts
```

## Architecture

```mermaid
flowchart LR
    Browser[Web Browser] --> Frontend[Next.js Frontend]
    Desktop[Electron Desktop] --> Frontend
    CLI[dbbridge CLI] --> API[Spring Boot API]
    CLI --> Engine[Migration Engine]
    Frontend --> API
    API --> Postgres[(Internal PostgreSQL)]
    API --> Engine
    Engine --> Connectors[SQL & NoSQL Connectors]
```

## Supported database families

DB Bridge ships with connector implementations and coverage profiles across relational, document, key-value, wide-column, graph, search, time-series, and vector systems. Check the live catalog in the web app (`/catalog`), via the CLI (`dbbridge catalog`), or in the [supported databases guide](docs/docs/databases.mdx) for exact capability and pair compatibility status.

Core Docker-tested connectors include **PostgreSQL**, **MySQL**, **MariaDB**, **SQLite**, **H2**, **MongoDB**, and **Redis**, with additional connectors/profiles for SQL Server, Oracle, DB2, CockroachDB, DuckDB, Firebird, HSQLDB, Derby, Cassandra, CouchDB, Couchbase, DynamoDB, Neo4j, Elasticsearch, InfluxDB, TimescaleDB, and more.

> **Important:** Always verify exact pair compatibility and capability flags in `/api/v1/compatibility/matrix` or `dbbridge pair-matrix` before running a migration.

## Quick start with Docker Compose

### Prerequisites

- Docker with Docker Compose v2
- Ports `3000`, `8080`, and `5432` available (configurable in `.env`)

### 1. Create your `.env` file

```bash
git clone https://github.com/adityakalambe01/db-bridge.git
cd db-bridge
cp .env.example .env
```

For **local development**, open `.env` and review these key settings:

```dotenv
POSTGRES_DB=dbbridge
POSTGRES_USER=dbbridge
POSTGRES_PASSWORD=password

API_PORT=8080
FRONTEND_PORT=3000

DBBRIDGE_CREDENTIAL_KEY=replace-with-a-strong-random-key
DBBRIDGE_BOOTSTRAP_MODE=local
DBBRIDGE_REQUIRE_HTTPS=false
SERVER_SSL_ENABLED=false
DBBRIDGE_CORS_ALLOWED_ORIGINS=http://127.0.0.1:3000,http://localhost:3000

PUBLIC_API_BASE_URL=http://localhost:8080
NEXT_PUBLIC_API_BASE_URL=http://localhost:8080
DBBRIDGE_API_BASE_URL=http://127.0.0.1:8080

TEST_MODE=false
NEXT_PUBLIC_TEST_MODE=false
```

> **Note:** Your **customer source and target databases** are configured inside the web or desktop app under **Connections**—never in `.env`.

### 2. Start the stack

Standard stack (internal PostgreSQL + backend + frontend):

```bash
docker compose up --build -d
```

Optional: enable Docker-managed test databases (`test-postgres`, `test-mysql`, `test-mariadb`, `test-mongodb`, `test-redis`):

```dotenv
TEST_MODE=true
NEXT_PUBLIC_TEST_MODE=true
COMPOSE_PROFILES=test
```

```bash
COMPOSE_PROFILES=test docker compose up --build -d
```

### 3. Open DB Bridge

- **Web Dashboard:** `http://localhost:3000`
- **API Base URL:** `http://localhost:8080`
- **Health Check:** `http://localhost:8080/actuator/health`
- **System Status:** `http://localhost:8080/api/v1/status`

In `local` bootstrap mode (`DBBRIDGE_BOOTSTRAP_MODE=local`), you can sign in locally with `admin` / `admin` or create a new account from `/signup`. Change all secrets before exposing DB Bridge outside your machine.

## Production deployment

Use the hardened overlay `docker-compose.prod.yml` with strong secrets:

```dotenv
POSTGRES_PASSWORD=<at-least-12-chars-non-default>
DBBRIDGE_CREDENTIAL_KEY=<at-least-32-chars-random>   # openssl rand -base64 32
DBBRIDGE_BOOTSTRAP_MODE=production
DBBRIDGE_BOOTSTRAP_PASSWORD=<at-least-16-chars-no-admin>
DBBRIDGE_REQUIRE_HTTPS=true
PUBLIC_API_BASE_URL=https://api.example.com
TEST_MODE=false
NEXT_PUBLIC_TEST_MODE=false
```

```bash
docker compose -f docker-compose.yml -f docker-compose.prod.yml up -d --build
```

See the [Deployment Guide](docs/docs/deployment.mdx) and [Configuration & `.env` Reference](docs/docs/configuration.mdx) for TLS, reverse-proxy headers, key rotation, rate limiting, and destination allowlists.

## Local development

See [DEVELOPMENT.md](DEVELOPMENT.md) for Java/Maven, Node/Next.js, CLI, Electron desktop, and documentation development commands.

```bash
# Docs site
cd docs
npm install
npm start       # local dev server
npm run build   # production static build
```

## Security highlights

- Encrypted saved connection secrets using `DBBRIDGE_CREDENTIAL_KEY` with zero-downtime rotation via `DBBRIDGE_CREDENTIAL_PREVIOUS_KEY`
- Explicit bootstrap modes (`local` vs `production`) and role-based accounts
- HTTPS enforcement (`DBBRIDGE_REQUIRE_HTTPS=true`) and SSL keystore configuration
- Configurable CORS origins (`DBBRIDGE_CORS_ALLOWED_ORIGINS`) and trusted proxy forwarding
- Built-in API rate limiting (`DBBRIDGE_RATE_LIMIT_*`)
- Destination allowlist (`DBBRIDGE_DESTINATION_ALLOWLIST`) for SSRF protection
- Secret redaction in CLI and error responses

See [Security documentation](docs/docs/security.mdx) for details.

## Documentation & roadmap

- Full documentation source lives in [`docs/`](docs/)
- System architecture overview: [ARCHITECTURE.md](ARCHITECTURE.md)
- Developer guide: [DEVELOPMENT.md](DEVELOPMENT.md)
- Project roadmap: [ROADMAP.md](ROADMAP.md)
- Repository rules: [AGENTS.md](AGENTS.md)

## Collaboration, issues & feature requests

For collaboration, questions, bug reports, feature requests, or anything else related to DB Bridge:

- **GitHub Issues:** [Raise an issue or feature request on GitHub](https://github.com/adityakalambe01/db-bridge/issues)
- **Email:** [admin@innodaredevil.com](mailto:admin@innodaredevil.com)
- **Website:** [https://innodaredevil.com/](https://innodaredevil.com/)

## License

Apache License 2.0. See [LICENSE](LICENSE).
