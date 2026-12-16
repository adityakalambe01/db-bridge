# Feature 02 — Electron security shell and CI

**Status:** Not started  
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

- [ ] Pin Electron/build tooling and define supported OS targets.
- [ ] Add secure default BrowserWindow configuration.
- [ ] Add navigation and `will-attach-webview`/new-window restrictions as applicable.
- [ ] Add API base URL configuration without hard-coded production origin.

**Test**

- Unit-test BrowserWindow security options and preload method allowlist.
- Test external links are opened only after URL scheme/host validation.
- Run desktop dev launch and packaged smoke test without database secrets in renderer storage.

## Task P01-F02-T02 — Establish CI across all products

**Implementation**

- Add GitHub Actions workflows under `.github/workflows/` for root Maven reactor, frontend lint/build, docs build, Docker Compose validation, integration tests as connectors are added, and signed release jobs in the release phase.
- Use pinned action versions and dependency caches; avoid passing secrets to pull-request builds.
- Add the 250-line checker from Feature 01 and dependency-boundary check for engine.

**Subtasks**

- [x] Add staged CI jobs for environment checks; parallel Maven, frontend and PostgreSQL tests; a full-stack connectivity check; Docusaurus build; Docker image pull/build/deployment and a second service smoke test; and a final result gate.
- [x] Add pull-request and push triggers with read-only repository permission and concurrency cancellation.
- [ ] Add separate desktop and integration-test jobs as their packages/profiles are implemented.
- [ ] Add the 250-line source-file check and engine dependency-boundary check.
- [ ] Add CodeQL/dependency review after verifying repository permissions; avoid secrets in forked PR workflows.

**Current implementation:** the staged GitHub Actions workflow is present. Connector-specific migration integration tests, desktop tests, source-size checks and security-analysis jobs remain planned.

**Test**

- Trigger workflow on a branch/PR and verify every job executes from clean checkout.
- Intentionally introduce a fixture failure in a local test copy to confirm CI fails nonzero.
- Confirm no secret is required for public build/test workflows.

## Task P01-F02-T03 — Record architectural/security decisions

**Subtasks**

- [ ] Document engine/API/client boundaries and Electron threat assumptions.
- [ ] Document unsupported features and current security gaps accurately.
- [ ] Link phase files from `todos/README.md` and update `ROADMAP.md`.

**Done when**

CI checks all modules and Electron refuses unsafe renderer privileges by default.
