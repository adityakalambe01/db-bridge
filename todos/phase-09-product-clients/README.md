# Phase 09 — Web, CLI, and Electron clients

**Status:** In progress. Backend history summary/report APIs, CLI exit codes/JSON/redaction, Electron migration IPC handlers, and accessible web history charts are implemented and unit-tested; live Playwright/Testcontainers parity runs and OS code-signing/packaging remain pending.

## 01. What we will do

Deliver complete migration workflows through browser, command line, and Electron desktop clients without duplicating migration business logic.

## 02. How to implement it

Use versioned OpenAPI and shared engine use cases. Web/Electron clients use the backend API; CLI may use engine locally or API-managed jobs. Electron renderer communicates through a narrow preload bridge.

## 03. Why this is needed

The project needs usable administration, automation, and desktop experiences with consistent results and safe credential handling.

## 04. Architecture

```mermaid
flowchart LR
    Web[Next.js] --> API[Spring API]
    Electron[Electron renderer] --> Preload[Restricted preload]
    Preload --> Main[Electron main]
    Main --> API
    CLI[Picocli] --> Engine[Shared engine]
    CLI --> API
    API --> Engine
```

## 05. Plan to build

1. Stabilize API/auth contracts.
2. Build functional web workflow backed by real APIs.
3. Add CLI commands and stable output/exit codes.
4. Integrate and package Electron securely across declared OS targets.

## 06. Feature files and task hierarchy

| Feature | Detailed TODOs |
|---|---|
| Browser dashboard, source/target setup, history and migration workflow | [01-web-application.md](01-web-application.md) |
| CLI commands and secure configuration | [02-cli-client.md](02-cli-client.md) |
| Electron desktop, source/target setup, history, IPC and packaging | [03-electron-desktop.md](03-electron-desktop.md) |

## 07. Testing

Playwright against real APIs/DB fixtures; CLI parser/exit-code/secret tests; Electron preload, IPC, navigation, CSP, packaged-app and OS smoke tests; accessibility and client parity checks.

## 08. Deployment

Host web/API behind TLS. Publish signed desktop installers and CLI artifacts with checksums. No external account or telemetry requirement.

## Work in every project folder

| Folder | Phase 09 responsibility |
|---|---|
| `backend/` | Stable API, authentication, job/report/event contracts. |
| `cli/` | Production CLI using shared engine/API. |
| `docs/` | Installation/use/reference guides for all clients. |
| `engine/` | Stable reusable migration use cases and config. |
| `frontend/` | Complete accessible web application. |
| `desktop/` | Secure Electron app using API and supported workflows. |
| `todos/` | Track parity, packaging, OS coverage and acceptance evidence. |

## Exit criteria

One supported pair can complete all workflow steps from web and CLI and desktop client, showing real backend results only.
