# Migration Engine Phases 04–10 Guide

This guide summarizes the implemented engine policies, catalog coverage, client endpoints, and production hardening controls.

## Phase 04 — SQL-to-NoSQL

- Mapping model: `DocumentMappingSpec` validates table/collection names, rejects reserved `$` prefixes and path collisions, and versions configuration snapshots.
- Deterministic IDs: `DeterministicIdGenerator` supports scalar keys, escaped composite strings, and SHA-256 composite digests.
- Relationship planning: `RelationshipPlanner` detects embedding cycles, flags unresolved relationships, warns on 1:N fan-out/document-size bounds, and orders reads topologically.
- BSON transformation: `BsonValueConverter` and `DocumentRowTransformer` preserve nulls, `Decimal128`, `Binary`, and temporal types without leaking row values in error messages.
- Key-value boundary: `SqlToKeyValueBoundary` blocks SQL-to-`KEY_VALUE` migrations unless explicit namespace, encoding, value shape, and collision policies are supplied.

## Phase 05 — NoSQL-to-SQL

- Shape profiling: `DocumentShapeProfiler` performs bounded scans, distinguishes absent vs explicit `null`, and flags approximate scans when sample limits are hit.
- Conservative inference: `TypeInferenceLattice` widens mixed numeric types safely and requires explicit user decisions for conflicting types, null-only fields, and nested structures.
- Shape evolution: `ShapeEvolutionGuard` enforces `FAIL_JOB`, `QUARANTINE_RECORD`, or `JSON_OVERFLOW_COLUMN` so unseen fields are never silently dropped.
- Normalization: `NormalizationPlanner` produces canonical SQL `TableDefinition`s for `JSON_COLUMN`, `FLATTEN`, and `CHILD_TABLE` strategies while preserving `_id` as `source_id`.

## Phase 06 — NoSQL-to-NoSQL

- Envelope: `NonRelationalEnvelope` preserves nested payloads, explicit nulls, TTL, revisions, vector metadata, graph metadata, and separates portable vs `vendor.*` metadata.
- Document copy: `DocumentCopyConfig` validates MongoDB-to-MongoDB rules, collision policy, batch bounds, and reports skipped source-only metadata.
- Pair compatibility: `NoSqlPairCompatibilityPlanner` classifies every source/target pair as `SUPPORTED`, `RESTRICTED`, `NEEDS_USER_DECISION`, or `UNSUPPORTED` using declared capabilities and required family policies.

## Phases 07 & 08 — Connector Coverage Catalog

- `ConnectorCatalog` tracks SQL Phases 1–5 (plus extra candidates) and NoSQL Phases 1–7 (plus separately tracked `VECTOR-BACKLOG`).
- Generic JDBC connectivity never promotes a database to supported; each entry carries an honest `SupportStatus`, driver/protocol, license note, and rationale.
- Query via API (`GET /api/v1/catalog`), CLI (`dbbridge catalog [--family] [--status] [--phase]`), or Web (`/catalog`).

## Phase 09 — Product Clients

- Backend APIs expose `/api/v1/catalog`, `/api/v1/catalog/{id}`, and `POST /api/v1/compatibility/check`.
- CLI adds `dbbridge catalog` alongside existing `connectors`, `connection-test`, `schema-inspect`, and `migration` commands.
- Frontend adds `/catalog` backed directly by `/api/v1/catalog`.

## Phase 10 — Security & Operations Checklist

- HTTP security headers (`nosniff`, `DENY`, `no-referrer`, `Permissions-Policy`, `no-store`) applied via `SecurityHeadersFilter`.
- Keep `TEST_MODE=true` in CI/dev so only Docker-managed databases are used; set `TEST_MODE=false` in production deployments.
- Back up metadata PostgreSQL (`pg_dump`), verify restore into an isolated container before upgrades, and validate TLS/HTTPS settings via `HttpsDeploymentValidator`.
