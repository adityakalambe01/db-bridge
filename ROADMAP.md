# Roadmap

## Phase 1 - Foundation

- Monorepo structure
- Spring Boot API
- Next.js dashboard shell
- Internal PostgreSQL configuration
- Docker Compose
- Connector and engine interfaces

## Phase 2 - Initial connectors

- PostgreSQL
- MySQL
- SQLite
- MongoDB
- Connection management
- Schema discovery

## Phase 3 - Migration engine

- Canonical schema
- SQL/NoSQL type mapping
- Batch extraction and loading
- Relationship and nested-data transformations
- Dry-run preview

## Phase 4 - Dashboard

- Dashboard metrics from API
- Migration wizard
- React Flow schema mapping
- Execution monitoring and SSE

## Phase 5 - Validation and recovery

- Count, key, consistency, and integrity validation
- JSON/CSV reports
- Persistent checkpoints and safe retry

## Phase 6 - CLI and expansion

- Picocli commands
- MariaDB, SQL Server, Redis, Oracle, Cassandra, and CouchDB
- Scheduled migrations
- CDC planning and optional transformation runtime

## Phase 7 - Production readiness

- Testcontainers coverage
- Security review
- Performance testing
- Docker optimization
- CI/CD and releases
