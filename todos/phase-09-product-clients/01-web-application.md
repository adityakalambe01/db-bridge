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
- [ ] Show only server-reported provider capabilities.
- [ ] Browse discovered schemas with pagination, sampling confidence and warnings.
- [ ] Add permission-denied and network failure UX.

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

## Task P09-F01-T04 — Frontend quality gates

- [ ] Keep source and test files <=250 lines.
- [ ] Run lint, TypeScript, unit/component tests, accessibility checks and production build.
- [ ] Document app routes, API configuration and browser security limitations.
