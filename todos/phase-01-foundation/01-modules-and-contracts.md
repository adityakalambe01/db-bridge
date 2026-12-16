# Feature 01 — Buildable modules and shared contracts

**Status:** Complete
**Phase:** [Phase 01](README.md)

## Feature goal

Make every application independently buildable while defining stable domain/configuration/API boundaries before feature development.

## Task P01-F01-T01 — Create Maven reactor modules

**Implementation**

- Convert root `pom.xml` into the versioned parent reactor and include `engine/`, `backend/`, and `cli/`.
- Give engine a plain Java library POM; keep Spring Web, Spring Security, and frontend dependencies out of it.
- Make backend and CLI depend on engine through public application/domain interfaces, not implementation packages.
- Keep each POM focused and avoid copying dependency/version declarations; use Maven dependency management.

**Subtasks**

- [x] Move/normalize backend module coordinates without breaking current backend test/application.
- [x] Create engine source/test layout and CLI Picocli bootstrap layout.
- [x] Configure Java 21 compilation, encoding, reproducible plugin versions, and test profiles.
- [x] Add root `mvn -B verify` and module-specific test commands to development docs.

**Test**

- [x] Run root `mvn -B verify` from a clean checkout.
- [x] Inspect engine dependency tree and fail if Spring Web or connector provider implementations appear in it.
- [x] Run backend context test, engine unit tests, and CLI command smoke test separately.

## Task P01-F01-T02 — Define versioned configuration and API conventions

**Implementation**

- Define stable IDs, timestamps (UTC), enum naming, error codes, optional/null semantics, and secret references.
- Use separate API DTOs and engine models; do not expose persistence entities as public request/response types.
- Version migration configuration explicitly and validate older versions through adapters/migrations rather than ad hoc field defaults.

**Subtasks**

- [x] Add versioned configuration model and secret-reference examples with no live credentials.
- [x] Define typed error envelope and safe diagnostic policy.
- [x] Record decisions in `docs/` and link to ADRs where needed.

**Test**

- [x] Add serialization round-trip and version-compatibility tests for the supported config version.
- [x] Verify unknown major versions and invalid required fields/secret references fail.
- [x] Assert serialized configuration contains secret references but no password material.

## Task P01-F01-T03 — Enforce maintainable source-file size

**Implementation**

- Add a CI script that checks tracked hand-written code/test files, counting blank lines and comments, against a 250-line maximum.
- Exclude generated code, build output, lockfiles, vendored code, and documentation.
- Require extraction by responsibility when a file approaches the limit; do not create meaningless fragments.

**Subtasks**

- [x] Implement a deterministic source-file selection list for Java, TS/JS, CSS, shell, tests, and source config.
- [x] Add an actionable failure message with offending file and line count.
- [x] Include the rule in root `AGENTS.md` and contribution docs.

**Test**

- [x] Fixture test for 250 accepted lines and 251 rejected lines.
- [x] Verify generated folders and lockfiles are excluded.
- [x] Run the check in CI and locally.
