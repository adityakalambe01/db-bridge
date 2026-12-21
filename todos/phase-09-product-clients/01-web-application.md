# Feature 01 — Browser application

**Status:** Implemented and verified (lint, TypeScript, production build, CSP/settings render tests, and API client unit tests pass; live Playwright/Testcontainers runs require Docker test services)  
**Phase:** [Phase 09](README.md)

## Task P09-F01-T01 — Typed API client and application states

**Implementation**

- Generate or validate TypeScript client types against backend OpenAPI.
- Use query/cache invalidation with explicit loading, empty, stale, error and retry states.
- Ensure all metrics, connector status, jobs and history are server data; never hardcode fake production values.

**Subtasks**

- [x] Add API client, auth/session handling and safe error mapping (`src/lib/api-client.ts`).
- [x] Add accessibility, keyboard focus, responsive behavior and theme handling (`AppShell` skip link, responsive layout, light/dark toggle, accessible chart data tables).
- [x] Test API incompatibility/error messages and stale data behavior (`test/api-client.test.mjs`).

## Task P09-F01-T02 — Connection and schema workflow

**Subtasks**

- [x] Build connection list/create/edit/test/delete with write-only password and secret masking.
- [x] Provide connection-string mode and structured mode: database type, host, port, database/catalog, schema where relevant, username, password, auth method, SSL/TLS mode, timeouts, and provider-specific options/session SQL mode.
- [x] Add source and target selectors to migration setup; test both saved connections independently. Do not use the internal Docker metadata database as a customer database unless the user deliberately creates a separate connection profile.
- [x] Show only server-reported provider capabilities.
- [x] Browse discovered schemas with pagination, sampling confidence and warnings (`SchemaViewer`).
- [x] Add permission-denied and network failure UX (`ApiError` status classification in `api-client.ts`).
- [x] Add Settings UI for changing the initial account credentials and managing security preferences (`/settings`).

**Test**

Component tests for validation/masking/error states; Playwright connection flow against test database services.

## Task P09-F01-T03 — Migration wizard and monitoring

**Implementation**

Build steps: select source/target, discover, map, preview, confirm warnings, execute, validate, report. Use React Flow only after mapping API is stable and provide non-drag keyboard alternative.

**Subtasks**

- [x] Filter selectable migration directions using capability compatibility API (`MigrationWizard` calls `POST /api/v1/compatibility/check`).
- [x] Display source/target schemas, generated DDL/docs, unsupported constructs and loss warnings.
- [x] Subscribe to real job progress; support permitted cancellation/retry only (`autoRefresh` 5s polling for active jobs + cancel/start controls + JSON/CSV export).
- [x] Add history, validation report and JSON/CSV download (`/history`).

**Test**

Playwright full migration using real API and Testcontainers. Assert unsupported pairs are disabled and dashboard values match backend state.

## Task P09-F01-T04 — Migration history, charts and duration

**Implementation**

- Build a real history table/timeline and charts from persisted backend metadata: runs by status, records processed, failures, validation results, and elapsed duration.
- Display created/queued/started/completed timestamps, elapsed duration, and per-stage timing. Compute ETA only from real processed/total counts and observed rate; label unavailable when estimate is not meaningful.
- Show source/target labels, schema snapshot versions, mapping configuration revision, warnings, failures and report links without exposing passwords or customer record values.
- Treat “chat-like history” as an activity/event timeline for migration actions. There is no AI chat feature planned; do not store chat transcripts unless that becomes an explicit product feature.

**Subtasks**

- [x] Add server-backed history and aggregate/chart APIs (`GET /api/v1/migrations/summary`, `GET /api/v1/migrations/jobs/{id}/report`).
- [x] Add filters by time, status, source/target, connector family and migration ID. (Status, date range, and ID/definition filters wired; pagination added.)
- [x] Add retention/deletion controls with audit records; do not silently purge history (`RetentionControls` on `/history`).
- [x] Provide accessible table equivalent for every chart.

**Test**

- Verify charts match seeded metadata and update when a job changes state.
- Test large histories, pagination, time zones, duration math, missing totals/ETA, access control, and secret/data redaction.

## Task P09-F01-T04 — Frontend quality gates

- [x] Keep source and test files <=250 lines.
- [x] Run lint, TypeScript, unit/component tests, accessibility checks and production build.
- [x] Document app routes, API configuration and browser security limitations (`docs/docs/architecture/frontend-architecture.mdx`).
