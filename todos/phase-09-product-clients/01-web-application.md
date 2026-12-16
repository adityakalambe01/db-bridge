# Feature 01 — Browser application

**Status:** Not started  
**Phase:** [Phase 09](README.md)

## Task P09-F01-T01 — Typed API client and application states

**Implementation**

- Generate or validate TypeScript client types against backend OpenAPI.
- Use query/cache invalidation with explicit loading, empty, stale, error and retry states.
- Ensure all metrics, connector status, jobs and history are server data; never hardcode fake production values.

**Subtasks**

- [ ] Add API client, auth/session handling and safe error mapping.
- [ ] Add accessibility, keyboard focus, responsive behavior and theme handling.
- [ ] Test API incompatibility/error messages and stale data behavior.

## Task P09-F01-T02 — Connection and schema workflow

**Subtasks**

- [ ] Build connection list/create/edit/test/delete with write-only password and secret masking.
- [ ] Provide connection-string mode and structured mode: database type, host, port, database/catalog, schema where relevant, username, password, auth method, SSL/TLS mode, timeouts, and provider-specific options/session SQL mode.
- [ ] Add source and target selectors to migration setup; test both saved connections independently. Do not use the internal Docker metadata database as a customer database unless the user deliberately creates a separate connection profile.
- [ ] Show only server-reported provider capabilities.
- [ ] Browse discovered schemas with pagination, sampling confidence and warnings.
- [ ] Add permission-denied and network failure UX.
- [ ] Add Settings UI for changing the initial account credentials and managing security preferences.

**Test**

Component tests for validation/masking/error states; Playwright connection flow against test database services.

## Task P09-F01-T03 — Migration wizard and monitoring

**Implementation**

Build steps: select source/target, discover, map, preview, confirm warnings, execute, validate, report. Use React Flow only after mapping API is stable and provide non-drag keyboard alternative.

**Subtasks**

- [ ] Filter selectable migration directions using capability compatibility API.
- [ ] Display source/target schemas, generated DDL/docs, unsupported constructs and loss warnings.
- [ ] Subscribe to real job progress; support permitted cancellation/retry only.
- [ ] Add history, validation report and JSON/CSV download.

**Test**

Playwright full migration using real API and Testcontainers. Assert unsupported pairs are disabled and dashboard values match backend state.

## Task P09-F01-T04 — Migration history, charts and duration

**Implementation**

- Build a real history table/timeline and charts from persisted backend metadata: runs by status, records processed, failures, validation results, and elapsed duration.
- Display created/queued/started/completed timestamps, elapsed duration, and per-stage timing. Compute ETA only from real processed/total counts and observed rate; label unavailable when estimate is not meaningful.
- Show source/target labels, schema snapshot versions, mapping configuration revision, warnings, failures and report links without exposing passwords or customer record values.
- Treat “chat-like history” as an activity/event timeline for migration actions. There is no AI chat feature planned; do not store chat transcripts unless that becomes an explicit product feature.

**Subtasks**

- [ ] Add server-backed history and aggregate/chart APIs.
- [ ] Add filters by time, status, source/target, connector family and migration ID.
- [ ] Add retention/deletion controls with audit records; do not silently purge history.
- [ ] Provide accessible table equivalent for every chart.

**Test**

- Verify charts match seeded metadata and update when a job changes state.
- Test large histories, pagination, time zones, duration math, missing totals/ETA, access control, and secret/data redaction.

## Task P09-F01-T04 — Frontend quality gates

- [ ] Keep source and test files <=250 lines.
- [ ] Run lint, TypeScript, unit/component tests, accessibility checks and production build.
- [ ] Document app routes, API configuration and browser security limitations.
