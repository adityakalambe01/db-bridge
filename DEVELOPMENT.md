# Development

## Prerequisites

- Java 21+
- Maven 3.9+
- Node.js 22.12+
- Docker with Compose v2
- Electron (pinned in `desktop/package.json`)

## Environment setup

Copy the template and review the variables you need for local development:

```bash
cp .env.example .env
```

Key local settings in `.env`:

- `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD` — internal metadata database
- `API_PORT` (`8080`), `FRONTEND_PORT` (`3000`) — host ports
- `DBBRIDGE_CREDENTIAL_KEY` — encryption key for saved database passwords (at least 16 chars in local dev, 32+ chars in production)
- `DBBRIDGE_BOOTSTRAP_MODE=local` — enables local dev bootstrap (`admin`/`admin`)
- `DBBRIDGE_REQUIRE_HTTPS=false` and `SERVER_SSL_ENABLED=false` — allow plain HTTP locally
- `TEST_MODE=true` + `COMPOSE_PROFILES=test` — when running against Docker-managed test databases

See [`docs/docs/deployment/environment-variables.mdx`](docs/docs/deployment/environment-variables.mdx) for the full reference.

## Backend

```bash
cd backend
mvn test
mvn spring-boot:run
```

The API listens on port `8080` by default.

## Frontend

```bash
cd frontend
npm install
npm run lint
npm run build
npm run dev
```

The dashboard listens on port `3000` by default.

## CLI

```bash
mvn -pl cli -am package
./cli/scripts/dbbridge --help
```

Set `DBBRIDGE_USERNAME` and `DBBRIDGE_PASSWORD` when calling authenticated API endpoints from the CLI. Override the JAR path with `DBBRIDGE_CLI_JAR`.

## Electron desktop shell

Start the backend and frontend first, then launch Electron:

```bash
cd desktop
npm ci
npm run dev
```

Override the local URLs with `DB_BRIDGE_DESKTOP_URL` (default `http://127.0.0.1:3000`) and `DB_BRIDGE_API_URL` (default `http://127.0.0.1:8080`).

## Documentation site

```bash
cd docs
npm install
npm start       # dev server with live reload
npm run build   # verify static build & check for broken links
```

## Docker Compose

Standard stack:

```bash
docker compose up --build -d
```

With Docker test databases (`test-postgres`, `test-mysql`, `test-mariadb`, `test-mongodb`, `test-redis`):

```bash
COMPOSE_PROFILES=test TEST_MODE=true docker compose up --build -d
```

Production hardened overlay:

```bash
docker compose -f docker-compose.yml -f docker-compose.prod.yml up -d --build
```

## Verification

Run repository-wide checks before opening a pull request:

```bash
mvn --batch-mode verify
python3 scripts/check_source_size.py
scripts/check_engine_dependencies.sh
```

Hand-written source and test files must not exceed 250 lines. See [`AGENTS.md`](AGENTS.md) for all repository rules.
