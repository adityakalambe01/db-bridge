# Phase 01 — Platform foundation and secure architecture

**Status:** Complete. Foundation modules, source gates, desktop security, account bootstrap, settings, and CI are implemented.

## 01. What we will do

Establish buildable module boundaries, shared contracts, CI, repository rules, security architecture, and a secure Electron shell before database migration features are added.

## 02. How to implement it

Split backend, engine, and CLI into Maven modules. Keep Next.js as the web renderer and add Electron main/preload/renderer separately. Keep engine independent of Spring and all clients. Use architecture decisions to record dependency and security choices. Enforce the repository 250-line limit on hand-written code/tests.

## 03. Why this is needed

Stable boundaries prevent migration logic duplication, vendor-specific coupling, overgrown files, and credential exposure through Electron or browser code.

## 04. Architecture

```mermaid
flowchart LR
    Web[Next.js] --> API[Spring Boot API]
    Desktop[Electron main/preload/renderer] --> API
    CLI[Picocli] --> Engine[Java engine]
    API --> Engine
    Engine --> SPI[Connector SPI]
    API --> Metadata[(PostgreSQL metadata)]
```

## 05. Plan to build

1. Confirm dependency boundaries and configuration/API versioning.
2. Make root Maven reactor and client toolchains build reproducibly.
3. Add secure Electron shell and CI rules.
4. Update repository/phase documentation; do not add fake migration features.

## 06. Feature files and task hierarchy

| Feature | Detailed TODOs |
|---|---|
| Maven modules, shared contracts, architecture rules | [01-modules-and-contracts.md](01-modules-and-contracts.md) |
| Electron security shell, CI, code-size guard | [02-desktop-security-and-ci.md](02-desktop-security-and-ci.md) |
| Initial administrator login and account settings | [03-admin-bootstrap-and-settings.md](03-admin-bootstrap-and-settings.md) |

Use the hierarchy in each feature file: **Feature → Task → Subtask checklist**. The feature file's status is authoritative; update this phase status and [master tracker](../README.md) only after every phase exit criterion is met.

## 07. Testing

Run root `mvn verify`, frontend lint/typecheck/build, CLI tests, Electron security/config tests, and docs build. Add architecture checks for engine dependency boundaries and an automated 250-line source-file check.

## 08. Deployment

Use Compose for local web/API development. Electron is a development build only until platform signing is established. Never commit signing keys, credentials, or `.env`.

## Work in every project folder

| Folder | Phase 01 responsibility |
|---|---|
| `backend/` | Establish API boundary, secure bootstrap configuration, and first-run admin setup. |
| `cli/` | Create the Picocli module skeleton and test harness. |
| `docs/` | Document boundaries, setup, threat assumptions and architecture decisions. |
| `engine/` | Create framework-independent engine module and test structure. |
| `frontend/` | Preserve shell, define typed API-client boundary, and plan settings/password rotation. |
| `desktop/` | Add secure Electron main/preload/renderer skeleton. |
| `todos/` | Maintain master, phase, feature and subtask statuses. |

## Exit criteria

All modules build in CI, Electron security settings are tested, all source/test files are within 250 lines, and no unimplemented migration feature is shown as working.
