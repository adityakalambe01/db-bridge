# Platform, security, and delivery

This tracker summarizes the cross-cutting platform, security, and delivery work across Phases 01–10. In-repo controls, unit/MockMvc/CLI/frontend checks, production Compose validation, and PostgreSQL 17 backup/restore drills are verified; live external Docker/3-client Playwright parity runs, OpenAPI/SSE enhancements, and external `SEC-006` gates remain tracked below.

## PLAT-01 — Secure connection management and credential encryption

**Status:** Implemented and verified in-repo.

- [x] Define connection DTOs that never return passwords or secret material (`ConnectionDtos`, `ConnectionService`).
- [x] Implement authenticated encryption at rest using a vetted JCE AEAD (AES-GCM) with versioned ciphertext format, unique nonce per encryption, key rotation strategy, and key supplied outside the database (`CredentialCipher`, `CredentialCipherTest`).
- [x] Replace the placeholder `DBBRIDGE_CREDENTIAL_KEY` contract with documented strong key validation and safe startup failure; never invent a fallback production key (`ProductionSecretValidator`, `ProductionSecretValidatorTest`).
- [x] Implement connection CRUD, secret update/clear semantics, connection testing, ownership checks, secret redaction, and audit events (`ConnectionController`, `ConnectionService`, `SecurityAuditLogger`).
- [x] Prevent SSRF and unsafe target connections: validate schemes/hosts/ports, block loopback/link-local/private ranges as policy requires, handle DNS rebinding, and support explicit self-host operator allowlists (`ConnectionRequestNormalizer`, `GenericJdbcBoundary`, `SecurityIntegrationTest`).

**Tests:** `CredentialCipherTest`, `ProductionSecretValidatorTest`, `ConnectionApiIntegrationTest`, `SecurityIntegrationTest`.

## PLAT-02 — Connection/schema/migration/report APIs and OpenAPI

**Status:** Endpoints, DTOs, auth, and CORS implemented; OpenAPI spec generation pending.

- [x] Add versioned endpoints for connection management, connection test, schema discovery, mapping validation/preview, migration create/start/status/cancel, events, history, compatibility matrix, and JSON/CSV report download.
- [x] Add request/response DTOs with validation and stable error codes; do not serialize domain entities directly (`ApiExceptionHandler`, `ApiError`).
- [x] Integration tests verify auth, status codes, body shapes, validation errors, and no secret leakage (`SecurityIntegrationTest`, `ConnectionApiIntegrationTest`, `MigrationHistoryIntegrationTest`, `CompatibilityControllerTest`).
- [ ] Add automated `springdoc-openapi` spec generation and OpenAPI schema contract check.
- [x] Configure CORS narrowly for the local frontend origin; document production reverse-proxy/TLS expectations (`HttpsDeploymentValidator`, `docs/docs/deployment/production-deployment.mdx`).

## PLAT-03 — Functional dashboard and migration wizard

**Status:** Implemented with typed fetch client; live Docker Playwright E2E pending.

- [x] Add typed API client (`frontend/src/lib/api-client.ts`, `frontend/test/api-client.test.mjs`). (Implemented as typed fetch client rather than TanStack Query + OpenAPI codegen.)
- [x] Implement real connection list/create/edit/test/delete flows with validation, loading, empty, error, and secret masking states (`frontend/src/app/connections/`).
- [x] Implement migration steps: source/target, schema discovery, mapping, preview, and explicit warning confirmation (`frontend/src/app/migrations/migration-wizard.tsx`).
- [x] Provide accessible non-drag wizard controls (`MigrationWizard`, `AppShell`).
- [x] Do not render fabricated counts, connector status, progress, or example migration history as live data.
- [ ] Run live Playwright E2E flow against API and Docker Testcontainers fixtures (`frontend/package.json` `test:connections`).

## PLAT-04 — Job progress, SSE, history, and reports UI

**Status:** Polling-based progress, history, and report downloads implemented; SSE push transport pending.

- [ ] Expose authenticated SSE job events with heartbeat and reconnect/last-event handling (currently uses authenticated 5s polling on `GET /api/v1/migrations/jobs/{id}/events` and `/timing`).
- [x] Show actual phase, processed/success/failed counts, throughput, ETA only when statistically reasonable (`MigrationEtaEstimator`), and live logs with secret/value redaction.
- [x] Implement cancellation/retry only when backend states permit it; expose terminal error details safely (`frontend/src/app/migrations/page.tsx`).
- [x] Build migration history and validation report views/downloads backed by API (`frontend/src/app/history/`).

## PLAT-05 — CLI backed by the same engine

**Status:** Implemented and verified via unit tests; Testcontainers CLI E2E pending.

- [x] Add Picocli `cli` Maven module depending on `engine`, not Spring controllers (`cli/pom.xml`, `DbBridgeCommand`).
- [x] Implement `--version`, `connectors`, `catalog`, `pair-matrix`, `connection-test`, `schema-inspect`, and `migration` (`validate`/`preview`/`run`/`status`/`cancel`/`report`).
- [x] Support protected config-file permissions and secret environment/reference inputs; do not print secret values (`CliConfigLoader`, `CliSecretResolver`, `CliSecretRedactor`, `CliSecretSafetyTest`).
- [x] Reuse engine services and configuration types; avoid a second copy of migration logic.

## PLAT-06 — Authentication, authorization, audit, rate limits, and threat controls

**Status:** Implemented and verified in-repo.

- [x] Implement real identity/user provisioning and secure bootstrap flow (`AdministratorBootstrap`, `AdministratorBootstrapTest`, `PostgresBootstrapIntegrationTest`).
- [x] Define roles and ownership boundaries for connections, migrations, reports, and settings (`SecurityIntegrationTest`).
- [x] Protect state-changing endpoints with CSRF-appropriate strategy, rate limits, request size/time limits, security headers, and audit log (`ApiRateLimitFilter`, `SecurityHeadersFilter`, `SecurityAuditLogger`).
- [x] Redact passwords, tokens, connection strings, SQL values, and sample records from logs and exception responses (`SecurityAuditLoggerTest`, `CliSecretRedactor`).
- [x] Threat-model SSRF, SQL injection, path traversal/config uploads, denial of service through large schemas/records, and cross-tenant access (`docs/docs/security/threat-model.mdx`).

## PLAT-07 — Production Docker, backups, upgrades, and operational checks

**Status:** Verified in-repo and via PostgreSQL 17 backup/restore drills.

- [x] Replace dev defaults with secure startup validation and clearly separate local-only defaults from production settings (`ProductionSecretValidator`, `docker-compose.prod.yml`).
- [x] Add non-root users, pinned images/dependency versions, graceful shutdown, resource/time limits, health/readiness probes, and network segmentation guidance (`docker-compose.prod.yml`, `scripts/verify_prod_compose.sh`).
- [x] Decide worker architecture: in-process bounded streaming executor (`StreamingTableExecutor`) without an unnecessary separate worker container.
- [x] Add metadata DB backup/restore runbooks and test restore (`scripts/backup_restore_postgres.sh`, `scripts/test_backup_restore_script.sh`, `docs/docs/deployment/backups.mdx`).
- [x] Document secrets, reverse proxy/TLS, ports, volumes, upgrade/migration procedure, and recovery (`docs/docs/deployment/production-deployment.mdx`, `upgrades.mdx`, `operations-runbook.mdx`).

## PLAT-08 — Complete tests, docs, performance, and release gates

**Status:** In-repo gates complete; external `SEC-006` release gate pending.

- [x] Add unit tests for model, mapping, transformation, validation, error paths, and security-sensitive helpers.
- [x] Add Testcontainers integration coverage for initial connectors and matrix pairs (`DatabasePairMatrixTest`, `SqlPairIntegrationTest`, `PostgreSqlToMongoDbIntegrationTest`, `MySqlToMongoDbIntegrationTest`, `SqliteToMongoDbIntegrationTest`, `MongoToSqlPairIntegrationTest`, `MongoToMongoIntegrationTest`, `MongoToRedisIntegrationTest`).
- [x] Add performance/load benchmarks with bounded memory and reliability budgets (`ReliabilityBudgetsTest`, `CheckpointRecoveryVerifierTest`, `JobStageRecoveryTest`).
- [x] Update docs from tested implementation; include capability matrix and explicit unsupported features (`docs/docs/databases/capability-matrix.mdx`, `docs/docs/reference/compatibility.mdx`).
- [x] Configure CI for Maven verify, frontend lint/typecheck/build, Docusaurus build, integration tests, source-size checks, and release bundle checks (`.github/workflows/ci.yml`, `release-gate.yml`, `desktop-release.yml`).
- [x] Define release versioning, migration config compatibility, changelog, license/dependency notices, and rollback policy (`docs/docs/reference/release-checklist.mdx`).
- [ ] External release gate (`SEC-006`): independent penetration test, container CVE scan, and OS binary code-signing/notarization before public release tags.
