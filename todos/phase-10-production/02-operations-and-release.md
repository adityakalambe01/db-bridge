# Feature 02 — Operations and releases

**Status:** Not started  
**Phase:** [Phase 10](README.md)

## Task P10-F02-T01 — Production deployment and recovery

**Implementation**

- Harden Dockerfiles: non-root users, pinned bases, minimal runtime, health/readiness probes, graceful shutdown, resource limits and network boundaries.
- Provide secret injection and TLS/reverse-proxy guidance; prevent default local passwords from production startup.
- Implement versioned PostgreSQL schema migrations, backup/restore and rollback plan.

**Subtasks**

- [ ] Verify Compose config from clean env and startup dependencies.
- [ ] Test persistent restart, backup and actual restore into clean volume.
- [ ] Document database migration upgrade/downgrade limitations.
- [ ] Add operational metrics/logging without customer values or secrets.

**Test**

Automated Docker smoke, volume persistence, restore/upgrade/rollback, readiness and secret-default rejection tests.

## Task P10-F02-T02 — Release artifacts and compatibility support

**Implementation**

- Produce reproducible server, docs, CLI and Electron artifacts.
- Publish signatures/checksums, SBOM, dependency/license notices, changelog, known limitations and rollback instructions.
- Publish exact connector versions/capabilities and directed pair support based on passing test evidence.

**Subtasks**

- [ ] Define semantic versioning and migration-config compatibility.
- [ ] Set supported OS/runtime/server matrix and end-of-support policy.
- [ ] Add release CI gate for all unit/integration/docs/client/security checks.
- [ ] Create release checklist and incident/security reporting process.

**Test**

Rebuild artifacts from clean CI; verify signatures/checksums; check documentation links and support matrix against green jobs.

## Task P10-F02-T03 — Self-host operator documentation

- [ ] Document installation, upgrades, ports, resource sizing, TLS, backups, restore, monitoring and incident response.
- [ ] Test every command against the release Compose files.
- [ ] Clearly mark optional services and avoid mandatory InnoDareDevil cloud dependencies.

**Done when**

A new operator can install, upgrade, backup, restore and rollback using verified instructions, and each public supported database/pair has release evidence.
