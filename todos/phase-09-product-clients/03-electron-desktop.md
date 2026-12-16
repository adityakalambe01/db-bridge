# Feature 03 — Electron desktop client

**Status:** Not started  
**Phase:** [Phase 09](README.md)

## Task P09-F03-T01 — Use the shared app safely in Electron

**Implementation**

- Package the shared frontend locally or load a strictly trusted configured origin; never load arbitrary URLs.
- Keep Electron main process responsible only for window lifecycle, OS integration and narrowly scoped secure storage.
- Renderer uses the backend API and does not receive database driver access or long-lived DB secrets.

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

**Done when**

Desktop completes supported workflows through shared API with verified security boundaries on each advertised OS.
