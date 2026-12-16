# Development

## Prerequisites

- Java 21+
- Maven 3.9+
- Node.js 20+
- Docker with Compose
- Electron desktop tooling will be specified in `desktop/` when its package is created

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
