# Platform, security, and delivery

## PLAT-01 — Secure connection management and credential encryption

**Prerequisites:** security design review before storing customer credentials.

- [ ] Define connection DTOs that never return passwords or secret material.
- [ ] Implement authenticated encryption at rest using a vetted JCE AEAD (for example AES-GCM) with versioned ciphertext format, unique nonce per encryption, key rotation strategy, and key supplied outside the database.
- [ ] Replace the placeholder `DBBRIDGE_CREDENTIAL_KEY` contract with documented strong key validation and safe startup failure; never invent a fallback production key.
- [ ] Implement connection CRUD, secret update/clear semantics, connection testing, ownership checks, secret redaction, and audit events.
- [ ] Prevent SSRF and unsafe target connections: validate schemes/hosts/ports, block loopback/link-local/private ranges as policy requires, handle DNS rebinding, and support explicit self-host operator allowlists.

**Tests:** encryption/decryption round trip, wrong key/tamper rejection, nonce uniqueness, key rotation, secrets absent from API/logs/errors, invalid host/IP/DNS cases, permission checks.

## PLAT-02 — Connection/schema/migration/report APIs and OpenAPI

- [ ] Add versioned endpoints for connection management, connection test, schema discovery, mapping validation/preview, migration create/start/status/cancel, SSE events, history, and JSON/CSV report download.
- [ ] Add request/response DTOs with validation and stable error codes; do not serialize domain entities directly.
- [ ] Add OpenAPI generation and integration tests verifying auth, status codes, body shapes, validation errors, and no secret leakage.
- [ ] Configure CORS narrowly for the local frontend origin; document production reverse-proxy/TLS expectations.

**Tests:** Spring MockMvc/WebMvc tests for each endpoint plus end-to-end engine service tests; verify unauthenticated access denied to protected APIs.

## PLAT-03 — Functional dashboard and migration wizard

- [ ] Add TanStack Query client and typed API client generated/checked against OpenAPI.
- [ ] Implement real connection list/create/edit/test/delete flows with validation, loading, empty, error, and secret masking states.
- [ ] Implement migration steps: source/target, schema discovery, mapping, preview, and explicit warning confirmation.
- [ ] Use React Flow only after mapping API/model is stable; provide keyboard-accessible alternatives to drag-and-drop.
- [ ] Do not render fabricated counts, connector status, progress, or example migration history as live data.

**Tests:** component tests for forms and error/empty states; Playwright flow against API and Testcontainers fixture; accessibility checks for key flows.

## PLAT-04 — Job progress, SSE, history, and reports UI

- [ ] Expose authenticated SSE job events with heartbeat, reconnect/last-event handling, authorization per job, and event redaction.
- [ ] Show actual phase, processed/success/failed counts, throughput, ETA only when statistically reasonable, and live logs with secret/value redaction.
- [ ] Implement cancellation/retry only when backend states permit it; expose terminal error details safely.
- [ ] Build migration history and validation report views/downloads backed by API.

**Tests:** SSE ordering/reconnect/disconnect, permission boundaries, job-state transitions, UI updates from emitted events, export download and error handling.

## PLAT-05 — CLI backed by the same engine

- [ ] Add Picocli `cli` Maven module depending on `engine`, not Spring controllers.
- [ ] Implement `--version`, connector listing, connection test, schema inspect, migration validate/preview/run/status/cancel/report.
- [ ] Support protected config-file permissions and secret environment/reference inputs; do not print secret values.
- [ ] Reuse engine services and configuration types; avoid a second copy of migration logic.

**Tests:** command parsing and exit codes; CLI integration against Testcontainers; malformed config; secret redaction; cancellation and non-zero status on errors.

## PLAT-06 — Authentication, authorization, audit, rate limits, and threat controls

- [ ] Implement a real identity/user provisioning approach and secure bootstrap flow; current HTTP Basic configuration has no configured users.
- [ ] Define roles and ownership boundaries for connections, migrations, reports, and settings.
- [ ] Protect state-changing endpoints with CSRF-appropriate strategy, rate limits, request size/time limits, security headers, and audit log.
- [ ] Redact passwords, tokens, connection strings, SQL values, and sample records from logs and exception responses.
- [ ] Threat-model SSRF, SQL injection, path traversal/config uploads, denial of service through large schemas/records, and cross-tenant access (if multi-user mode is supported).

**Tests:** security integration tests, authorization matrix, malicious destination and payload tests, log-capture redaction assertions, rate-limit and request-size tests.

## PLAT-07 — Production Docker, backups, upgrades, and operational checks

- [ ] Replace dev defaults with secure startup validation and clearly separate local-only defaults from production settings.
- [ ] Add non-root users, pinned images/dependency versions, graceful shutdown, resource/time limits, health/readiness probes, and network segmentation guidance.
- [ ] Decide whether workers share backend process or require a distinct worker service; do not add a worker container until job execution architecture needs it.
- [ ] Add metadata DB backup/restore runbooks and test restore in CI or release checks.
- [ ] Document secrets, reverse proxy/TLS, ports, volumes, upgrade/migration procedure, and recovery.

**Tests:** `docker compose config`, clean Compose startup, health checks, persistence across restart, tested backup/restore, image scanning and container smoke tests.

## PLAT-08 — Complete tests, docs, performance, and release gates

- [ ] Add unit tests for model, mapping, transformation, validation, error paths, and security-sensitive helpers.
- [ ] Add Testcontainers integration coverage for each claimed connector and each claimed matrix pair.
- [ ] Add performance/load benchmarks with bounded memory and representative large datasets.
- [ ] Update docs from tested implementation; include capability matrix and explicit unsupported features.
- [ ] Configure CI for Maven verify, frontend lint/typecheck/build, Docusaurus build, integration tests, dependency/security scanning, and container smoke tests.
- [ ] Define release versioning, migration config compatibility, changelog, license/dependency notices, and rollback policy.

**Release gate:** no connector or migration pair is advertised unless its test matrix is green and documented. No production readiness claim until authentication, credential encryption, threat controls, backup/restore, and supported-pair integration tests are verified.
