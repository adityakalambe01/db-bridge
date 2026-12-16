# Development

## Prerequisites

- Java 21+
- Maven 3.9+
- Node.js 20+
- Docker with Compose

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

Run focused checks before completing each development phase:

```bash
cd backend && mvn test
cd frontend && npm run lint && npm run build
```
