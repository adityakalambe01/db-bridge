# Feature 03 — First-run administrator and settings

**Status:** Complete
**Phase:** [Phase 01](README.md)

## Feature goal

Provide the requested local first-login experience while preventing the default credential from becoming a production backdoor. Application login credentials are separate from the internal PostgreSQL database credentials.

## Task P01-F03-T01 — Bootstrap the first application administrator

**Implementation**

- On a fresh metadata database only, create an application account named `admin` with initial password `admin` for the local Docker development setup.
- Mark the account `passwordChangeRequired`; require changing the password before managing source/target connections or starting migrations.
- Never re-create/reset the account when metadata tables already contain users. A reset is an explicit operator recovery action.
- For production mode, do not silently use `admin/admin`: require a strong one-time bootstrap password from a secret/config input and force rotation on first login. Fail startup if production is configured with the known default.
- Do not reuse the app account as the PostgreSQL `POSTGRES_USER`/`POSTGRES_PASSWORD`.

**Subtasks**

- [x] Add Flyway schema for account, password hash, roles, bootstrap state and password-change-required flag.
- [x] Hash passwords with a current adaptive password hash (for example BCrypt with a reviewed work factor); never encrypt/store plaintext.
- [x] Implement atomic first-run creation to avoid duplicate bootstrap accounts on concurrent starts.
- [x] Add documented local login notice and production startup validation.

**Test**

- Fresh metadata DB creates exactly one `admin` account; second startup does not reset changed password.
- First login must rotate password; old password fails after change.
- Production startup rejects default password and missing bootstrap secret.
- Verify database and logs contain no plaintext password.

## Task P01-F03-T02 — Add account settings

**Implementation**

Add a protected Settings page and API for changing username/password, ending sessions, and displaying current account/security status. Require current password and policy validation for sensitive changes. Do not make this a source/target database connection form; those are managed separately in Phase 02.

**Subtasks**

- [x] Add account settings DTO/service/controller with authorization.
- [x] Add frontend form with masked password fields, strength/confirmation validation and clear success/error state.
- [x] Add equivalent desktop settings through the same API.
- [x] Audit password changes without recording the password value.
- [x] Clarify that HTTP Basic authentication is stateless and local clearing does not revoke server credentials.

**Test**

- Test current-password verification, password policy, unauthorized requests, session invalidation and audit redaction.
- Playwright/Electron tests ensure password fields are masked and never persisted in renderer storage.

## Task P01-F03-T03 — Document login and recovery

- [x] Document local first login as `admin` / `admin`, forced change, and why this must never remain in production.
- [x] Document safe administrative recovery without deleting migration metadata.
- [x] Document that metadata Postgres login credentials are not application login credentials.

**Done when**

Local Docker setup is approachable, production cannot retain the known default, and application password changes are persisted safely in metadata PostgreSQL.
