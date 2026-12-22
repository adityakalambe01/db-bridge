# Phase 10 — Production hardening and releases

**Status:** In progress (in-repo hardening, live 3-service `docker-compose.prod.yml` TLS startup, PostgreSQL 17 backup/restore & Flyway drills, and docs verified; external pen-test, container CVE scan, and binary code signing/notarization `SEC-006` remain pending per `AGENTS.md`).

## 01. What we will do

Harden verified workflows for self-hosted production, test security and recoverability, produce release artifacts, and publish honest compatibility/support information.

## 02. How to implement it

Use threat modeling, independent review, performance tests, recovery drills, image/dependency checks, and clean installation/upgrade testing. Base limits on measured workloads and publish exactly what is verified.

## 03. Why this is needed

Migration jobs handle credentials and potentially irreplaceable data. Reliability and security need evidence beyond a passing compile.

## 04. Architecture

```mermaid
flowchart TD
    CI[CI gates] --> Artifacts[Signed release artifacts]
    Secrets[Secure operator configuration] --> Runtime[Backend and engine]
    Runtime --> Checkpoints[Metadata/checkpoints]
    Checkpoints --> Backup[Verified backup/restore]
    Runtime --> Telemetry[Redacted audit/metrics/logs]
```

## 05. Plan to build

1. Complete security controls and review.
2. Benchmark and test recovery/failure behavior.
3. Verify backup/restore and upgrades.
4. Sign and scan release artifacts; publish support matrix and runbooks.

## 06. Feature files and task hierarchy

| Feature | Detailed TODOs |
|---|---|
| Security controls and reliability | [01-security-and-reliability.md](01-security-and-reliability.md) |
| Deployment, backup, release and support matrix | [02-operations-and-release.md](02-operations-and-release.md) |

## 07. Testing

Run all module tests, all advertised pair integration tests, resource benchmarks, security scans, clean Compose startup, persistence, restore, upgrade and rollback tests.

## 08. Deployment

Ship versioned Compose/container images, signed CLI/Electron packages, TLS/secret guidance, tested backup/restore, health probes and rollback instructions. Do not expose default credentials publicly.

## Work in every project folder

| Folder | Phase 10 responsibility |
|---|---|
| `backend/` | Auth, encryption, quotas, observability and reliable job execution. |
| `cli/` | Signed/checksummed releases and stable compatibility/error behavior. |
| `docs/` | Production, security, backup, recovery and release runbooks. |
| `engine/` | Performance, idempotency, recovery and connector capability evidence. |
| `frontend/` | Production headers, accessibility, error recovery and real progress. |
| `desktop/` | Signed/notarized packages, update integrity and OS-specific checks. |
| `todos/` | Release checklist, final evidence, lifecycle and follow-up tasks. |

## Exit criteria

Critical security findings are closed, backups restore, migrations recover safely, all public support claims match CI evidence, and install/upgrade procedures work from clean environments.
