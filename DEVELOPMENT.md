# Development

## Prerequisites

- Java 21+
- Maven 3.9+
- Node.js 22.12+
- Docker with Compose
- Electron 45.7.0 (pinned in `desktop/package.json`)
- Linux/macOS/Windows supported for development; Electron preload launch is smoke-tested in Linux CI

## Backend

```bash
cd backend
mvn spring-boot:run
```

The API listens on port 8080 by default.

## Frontend

```bash
cd frontend
npm install
npm run dev
```

The dashboard listens on port 3000 by default.

## Electron development shell

Start the backend and frontend in separate terminals, then start the Electron shell:

```bash
cd desktop
npm ci
npm run dev
```

Set `DB_BRIDGE_DESKTOP_URL` and `DB_BRIDGE_API_URL` to override the local service URLs.
The renderer uses the same account-settings page as the web client and invokes the
backend only through its bundled, allowlisted preload bridge.

## Docker

```bash
cp .env.example .env
docker compose up --build
```

## Validation

Run the full root reactor:

```bash
mvn --batch-mode verify
python3 scripts/check_source_size.py
scripts/check_engine_dependencies.sh
```

Run focused checks before completing each development phase:

```bash
cd backend && mvn test
cd frontend && npm run lint && npm run build
```

Follow the phased master tracker in [`todos/README.md`](todos/README.md) and repository-wide rules in [`AGENTS.md`](AGENTS.md). Hand-written code and test files must not exceed 250 lines.
