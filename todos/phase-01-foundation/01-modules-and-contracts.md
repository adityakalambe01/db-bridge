# Feature 01 — Buildable modules and shared contracts

**Status:** Not started  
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

- [ ] Move/normalize backend module coordinates without breaking current backend test/application.
- [ ] Create engine source/test layout and CLI Picocli bootstrap layout.
- [ ] Configure Java 21 compilation, encoding, reproducible plugin versions, and test profiles.
- [ ] Add root `mvn -B verify` and module-specific test commands to development docs.

**Test**

- Run root `mvn -B verify` from a clean checkout.
- Inspect engine dependency tree and fail if Spring Web or connector provider implementations appear in it.
- Run backend context test, engine unit tests, and CLI command smoke test separately.

## Task P01-F01-T02 — Define versioned configuration and API conventions

**Implementation**

- Define stable IDs, timestamps (UTC), enum naming, error codes, optional/null semantics, and secret references.
- Use separate API DTOs and engine models; do not expose persistence entities as public request/response types.
- Version migration configuration explicitly and validate older versions through adapters/migrations rather than ad hoc field defaults.

**Subtasks**

- [ ] Add configuration schema and validation examples with no live credentials.
- [ ] Define typed error envelope and safe diagnostic policy.
- [ ] Record decisions in `docs/` and link to ADRs where needed.

**Test**

- Add serialization compatibility tests for supported config versions.
- Verify unknown major versions and invalid fields fail with actionable errors.
- Assert password/token fields are excluded from DTO serialization.

## Task P01-F01-T03 — Enforce maintainable source-file size

**Implementation**

- Add a CI script that checks tracked hand-written code/test files, counting blank lines and comments, against a 250-line maximum.
- Exclude generated code, build output, lockfiles, vendored code, and documentation.
- Require extraction by responsibility when a file approaches the limit; do not create meaningless fragments.

**Subtasks**

- [ ] Implement a deterministic source-file selection list for Java, TS/JS, CSS, shell, tests, and source config.
- [ ] Add an actionable failure message with offending file and line count.
- [ ] Include the rule in root `AGENTS.md` and contribution docs.

**Test**

- Fixture test for 250 accepted lines and 251 rejected lines.
- Verify generated folders and lockfiles are excluded.
- Run the check in CI and locally.
