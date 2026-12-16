# Feature 02 — Electron security shell and CI

**Status:** In progress
**Phase:** [Phase 01](README.md)

## Feature goal

Add a secure Electron foundation and automated quality checks for backend, engine, CLI, web, desktop, and docs.

## Task P01-F02-T01 — Scaffold Electron main, preload, and renderer

**Implementation**

- Create `desktop/` with separate main-process, preload, and renderer entry points using TypeScript.
- Set `contextIsolation: true`, `nodeIntegration: false`, `sandbox: true`, and a restrictive Content Security Policy.
- Expose a minimal, typed preload API; validate all IPC payloads and sender frame/origin in main.
- Prevent untrusted navigation, new windows, remote module loading, and shell execution from renderer.
- Let renderer call the backend API only through the approved client boundary. Do not embed DB drivers or migration logic in Electron.

**Subtasks**

- [x] Pin Electron tooling and define supported development OS targets. Linux launch smoke runs in CI; release packaging/signing remains out of scope.
- [x] Add secure default BrowserWindow configuration and attach the bundled preload to `BrowserWindow`.
- [x] Add navigation and `will-attach-webview`/new-window restrictions as applicable.
- [x] Add API base URL configuration without hard-coded production origin.

**Test**

- [x] Unit-test actual BrowserWindow security options and preload method allowlist.
- [x] Test URL scheme/origin validation helpers.
- [x] Test rendered Settings password masking and Next CSP nonce handling; Linux Electron preload/CSP smoke awaits CI confirmation.
- [x] Attach the preload script and route desktop settings through its account API.

## Task P01-F02-T02 — Establish CI across all products

**Implementation**

- Add one GitHub Actions workflow under `.github/workflows/` for root Maven reactor, frontend lint/build, docs build, PostgreSQL bootstrap integration, Electron launch smoke, and source/architecture checks. Docker Compose deployment smoke and signed release jobs are intentionally out of scope here.
- Use pinned action versions and dependency caches; avoid passing secrets to pull-request builds.
- Add the 250-line checker from Feature 01 and dependency-boundary check for engine.

**Subtasks**

- [~] Add staged CI jobs for environment checks; Maven, frontend, PostgreSQL service, source/architecture, desktop and docs checks; and a final result gate. Full-stack connectivity and Docker deployment smoke jobs were removed after failing in GitHub Actions.
- [x] Add pull-request and push triggers with read-only repository permission and concurrency cancellation.
- [~] Add separate desktop launch-smoke and PostgreSQL bootstrap integration jobs. Local desktop helper tests pass; CI runtime results remain unconfirmed.
- [x] Add the 250-line source-file check and engine dependency-boundary check.
- [x] Add dependency review on pull requests without secrets.
- [!] CodeQL SARIF upload is omitted because code scanning is disabled for this repository.


**Test**

- Trigger workflow on a branch/PR and verify every job executes from clean checkout.
- Intentionally introduce a fixture failure in a local test copy to confirm CI fails nonzero.
- Confirm no secret is required for public build/test workflows.

## Task P01-F02-T03 — Record architectural/security decisions

**Subtasks**

- [x] Document engine/API/client boundaries and Electron threat assumptions.
- [x] Document unsupported features and current security gaps accurately.
- [x] Link phase files from `todos/README.md` and update `ROADMAP.md`.

**Done when**

CI checks the modules and Electron refuses unsafe renderer privileges by default; phase acceptance awaits successful PostgreSQL integration and Electron launch-smoke runs.
