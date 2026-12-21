# InnoDareDevil DB Bridge 

**Connect. Transform. Migrate. Validate.**

InnoDareDevil DB Bridge is an open-source, self-hostable database migration platform under Apache License 2.0. The repository is being built as a monorepo for SQL and NoSQL migration workflows. PostgreSQL, MySQL, and SQLite engine providers support connection testing, discovery, and bounded data operations; migration orchestration and source-to-target pairs are not implemented yet.

## Project status

Foundation implemented:

- Next.js dashboard shell
- Spring Boot 4 API
- Spring Security filter chain
- PostgreSQL metadata configuration
- Docker Compose deployment
- Health and system-status endpoints
- Docusaurus documentation application

Not yet implemented:

- Most database connectors (PostgreSQL, MySQL, and SQLite are currently implemented)
- Migration engine
- Product-level connection and schema discovery APIs
- Migration configuration or execution
- Validation and reports
- Picocli CLI
- Credential encryption
- Migration metrics

## Repository

```text
backend/    Spring Boot API
frontend/   Next.js dashboard
engine/     Reserved for the migration engine
cli/        Reserved for Picocli
desktop/    Planned Electron desktop client
docs/       Docusaurus documentation
todos/      Master tracker and phased implementation plans
```

## Architecture

```mermaid
flowchart LR
    Browser[Browser] --> Frontend[Next.js]
    Frontend --> API[Spring Boot]
    API --> Postgres[(Internal PostgreSQL)]
    API -. future .-> Engine[Migration Engine]
    Engine -. future .-> Connectors[Database Connectors]
```

## Supported databases

The [phased connector roadmap](docs/docs/databases/connector-roadmap.mdx) and [connector coverage catalog](todos/CONNECTOR-CATALOG.md) list relational, warehouse, document, key-value, wide-column, graph, search, time-series, and vector systems. PostgreSQL and SQLite providers are implemented for connection testing, discovery, and bounded reads/writes; no source-target migration pair is supported yet.

| Database | Current status |
|---|---|
| PostgreSQL | Engine provider implemented; migration pairs unsupported (also used for internal metadata) |
| MySQL | Engine provider implemented; migration pairs unsupported |
| SQLite | Engine provider implemented; migration pairs unsupported |
| MongoDB | Planned |
| MariaDB | Planned |
| SQL Server | Planned |
| Redis | Planned |
| Oracle | Planned |
| Cassandra | Planned |
| CouchDB | Planned |

## Quick installation

Requirements:

- Docker with Docker Compose v2
- Ports 3000, 8080, and 5432 available

```bash
git clone https://github.com/adityakalambe01/db-bridge.git
cd db-bridge
cp .env.example .env
docker compose up --build -d
```

The root `.env.example` configures only the Docker Compose stack and DB Bridge's internal metadata PostgreSQL. Customer source and target database connections will be created separately in the web/desktop application; do not put those credentials in `.env`.

Open:

- Frontend: `http://localhost:3000`
- API: `http://localhost:8080`
- Health: `http://localhost:8080/actuator/health`
- Status: `http://localhost:8080/api/v1/status`

Change the default passwords before using the stack outside a trusted local environment.

GitHub Actions runs a staged pipeline on pushes and pull requests: environment checks, parallel backend/frontend/database tests, full-stack connectivity checks, documentation build, then Docker image pulls/build/deployment and a second frontend/backend/database smoke test before the final CI result gate.

## Local development

Backend:

```bash
cd backend
mvn test
mvn spring-boot:run
```

Frontend:

```bash
cd frontend
npm install
npm run lint
npm run build
npm run dev
```

Documentation:

```bash
cd docs
npm install
npm start
```

Production documentation build:

```bash
cd docs
npm run build
```

## Security status

The API uses Spring Security HTTP Basic. Public routes are `/actuator/health`, `/actuator/info`, and `/api/v1/status`. Credential encryption, role provisioning, RBAC, rate limiting, audit logging, SSRF protection, and secret redaction are not implemented.

## Documentation

The documentation source is maintained in [`docs/`](docs/). A public documentation URL is not yet configured.

The detailed guides cover the current architecture and clearly label unimplemented functionality as planned or unsupported.

## Phased implementation plan

See [`todos/README.md`](todos/README.md) for the master tracker, ten project phases, broad SQL/NoSQL connector catalog, Electron desktop-client plan, testing and deployment tasks. See [`AGENTS.md`](AGENTS.md) for repository contribution and code-size rules.

## Implementation tracker

See [`todos/README.md`](todos/README.md) for the master implementation checklist and detailed plans for the migration engine, connectors, SQL/NoSQL migration directions, database-pair test matrix, platform security, and delivery.

## Contributing

See [DEVELOPMENT.md](DEVELOPMENT.md). Verify the repository before claiming a connector or migration feature is complete, and add focused tests for changes.

## License

Apache License 2.0. See [LICENSE](LICENSE).
