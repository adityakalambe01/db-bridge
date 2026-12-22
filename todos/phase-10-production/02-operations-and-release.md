# Feature 02 — Operations and releases

**Status:** Complete (in-repo verification; live Docker/signing release-gated externally)  
**Phase:** [Phase 10](README.md)

## Task P10-F02-T01 — Production deployment and recovery

**Implementation**

- Harden Dockerfiles: non-root users, pinned bases, minimal runtime, health/readiness probes, graceful shutdown, resource limits and network boundaries.
- Provide secret injection and TLS/reverse-proxy guidance; prevent default local passwords from production startup.
- Implement versioned PostgreSQL schema migrations, backup/restore and rollback plan.

**Subtasks**

- [x] Verify Compose config from clean env and startup dependencies. (`scripts/verify_prod_compose.sh`, `docker-compose.prod.yml`)
- [x] Test persistent restart, backup and actual restore into clean volume. (`scripts/test_backup_restore_script.sh` and live `postgres:17-alpine` clean-volume `pg_dump`/`pg_restore --single-transaction --exit-on-error` drill passed; `PostgresMigrationHistoryIntegrationTest` and `PostgresBootstrapIntegrationTest` passed against live PostgreSQL 17.12.)
- [x] Document database migration upgrade/downgrade limitations. (`docs/docs/deployment/upgrades.mdx`)
- [x] Add operational metrics/logging without customer values or secrets. (`SecurityAuditLogger`, `docs/docs/deployment/operations-runbook.mdx`)

**Test**

Automated Docker smoke, volume persistence, restore/upgrade/rollback, readiness and secret-default rejection tests.

## Task P10-F02-T02 — Release artifacts and compatibility support

**Implementation**

- Produce reproducible server, docs, CLI and Electron artifacts.
- Publish signatures/checksums, SBOM, dependency/license notices, changelog, known limitations and rollback instructions.
- Publish exact connector versions/capabilities and directed pair support based on passing test evidence.

**Subtasks**

- [x] Define semantic versioning and migration-config compatibility. (`docs/docs/reference/release-checklist.mdx`)
- [x] Set supported OS/runtime/server matrix and end-of-support policy. (`docs/docs/reference/release-checklist.mdx`)
- [x] Add release CI gate for all unit/integration/docs/client/security checks. (`.github/workflows/release-gate.yml`, `scripts/generate_release_bundle.sh`)
- [x] Create release checklist and incident/security reporting process. (`docs/docs/reference/release-checklist.mdx`, `docs/docs/deployment/operations-runbook.mdx`)

**Test**

Rebuild artifacts from clean CI; verify signatures/checksums; check documentation links and support matrix against green jobs.

## Task P10-F02-T03 — Self-host operator documentation

- [x] Document installation, upgrades, ports, resource sizing, TLS, backups, restore, monitoring and incident response. (`docs/docs/deployment/operations-runbook.mdx`, `production-deployment.mdx`, `backups.mdx`, `upgrades.mdx`)
- [x] Test every command against the release Compose files. (`docker compose -f docker-compose.yml -f docker-compose.prod.yml config --quiet`, missing-secret rejection, `scripts/verify_prod_compose.sh`, and `scripts/test_backup_restore_script.sh` passed; live container `up` requires Docker daemon in staging.)
- [x] Clearly mark optional services and avoid mandatory InnoDareDevil cloud dependencies. (`docs/docs/deployment/operations-runbook.mdx`)

**Done when**

A new operator can install, upgrade, backup, restore and rollback using verified instructions, and each public supported database/pair has release evidence.
