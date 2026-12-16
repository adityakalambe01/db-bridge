# Feature 03 — Electron desktop client

**Status:** Not started  
**Phase:** [Phase 09](README.md)

## Task P09-F03-T01 — Use the shared app safely in Electron

**Implementation**

- Package the shared frontend locally or load a strictly trusted configured origin; never load arbitrary URLs.
- Keep Electron main process responsible only for window lifecycle, OS integration and narrowly scoped secure storage.
- Renderer uses the backend API and does not receive database driver access or long-lived DB secrets.
- Provide the same connection-string and structured source/target forms as web, backed by API profiles; do not put customer connection values in the desktop app's `.env` or renderer storage.
- Keep Docker Compose `.env` limited to launching the local DB Bridge services and its internal metadata PostgreSQL.

**Subtasks**

- [ ] Define signed-app API endpoint configuration with certificate/TLS verification.
- [ ] Enforce CSP, navigation allowlist, `contextIsolation`, sandbox, and disabled Node integration.
- [ ] Define login/session behavior and secure logout/token clearing.

**Test**

Packaged smoke test, TLS failure test, untrusted navigation test, renderer node-access denial test.

## Task P09-F03-T02 — Implement preload IPC and OS integration

**Implementation**

- Expose a minimal typed set of methods from preload; validate sender, payload schema, origin, size, and permissions in main.
- Do not expose generic filesystem, shell, process execution, or unrestricted IPC functions.
- Use OS keychain only for approved session credentials; do not save database passwords in renderer local storage.

**Subtasks**

- [ ] Add IPC allowlist and runtime validation.
- [ ] Add external-link opening with scheme/host restrictions.
- [ ] Add safe local config import/export if needed, with path/size validation and secret redaction.

**Test**

Unit-test IPC authorization and payload rejection. Run Electron security checklist against packaged app.

## Task P09-F03-T03 — Cross-platform packaging and updates

- [ ] Select supported Windows/macOS/Linux versions and packaging technology.
- [ ] Establish code-signing/notarization and update-signature process without committing keys.
- [ ] Test upgrade, rollback and config preservation on each declared OS.
- [ ] Publish checksum, SBOM, release notes, and docs.

## Task P09-F03-T04 — Desktop migration history and settings

- [ ] Provide real migration timeline/charts from backend history and metadata APIs.
- [ ] Show elapsed/phase duration and server-calculated ETA only when enough progress data exists.
- [ ] Include source/target profiles, schema snapshot, mapping revision, validation report and job logs with sensitive-value redaction.
- [ ] Use shared Settings API for password rotation and account changes.

**Test**

Verify desktop history matches web/backend state and chart accessibility alternatives; test log/report redaction and secure sign-out.

**Done when**

Desktop completes supported workflows through shared API with verified security boundaries on each advertised OS.
