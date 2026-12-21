# Repository-wide agent and contributor instructions

These rules apply to all new and modified code in this repository. More-specific instructions in a folder may add constraints, but must not weaken these rules.

## Code size and modularity

- Keep every hand-written source code file at **250 lines or fewer**. Count blank lines and comments. If a file approaches the limit, split it by responsibility before adding more code.
- The limit applies to Java, TypeScript/JavaScript, CSS, shell scripts, tests, and source-like configuration. It does not apply to generated output, lockfiles, vendored code, CI/CD workflow/configuration files (for example `.github/workflows/*.yml`), or prose documentation.
- Prefer cohesive, small types/modules over one large service or component. Avoid splitting files into meaningless fragments merely to meet the limit.
- Add a test file alongside the behavior it verifies; test files are subject to the same 250-line limit.
- Do not check in generated build output, credentials, real customer data, or local environment files.
- Do not add watermarks, signatures, badges, or promotional attribution identifying coding agents or AI assistants in product code, UI, documentation, assets, test fixtures, or generated deliverables unless explicitly requested.

## Architecture

- Keep migration-domain and connector logic in `engine/`; do not put it in Spring controllers, frontend code, CLI commands, or Electron renderer code.
- Keep `backend/` responsible for API, identity/access control, metadata persistence, job scheduling/orchestration adapters, and transport.
- Keep `cli/`, `frontend/`, and `desktop/` as clients of documented engine/API use cases; do not duplicate migration business logic.
- Do not expose credentials to browser/Electron renderer processes or logs. Electron must use a secure preload boundary, context isolation, and disabled Node integration.
- Support SQL, document, key-value, wide-column, graph, search, time-series, and vector systems through accurate connector-specific models and declared capabilities. Do not claim universal support from a generic connection test.
- Unknown or lossy conversions must be explicit, reviewable, and covered by tests. Never silently drop records or fields.

## Implementation and verification

- Inspect the relevant module guidance and existing patterns before changing code.
- Implement the smallest complete behavior, including input validation, useful errors, tests, and directly related docs.
- Use parameterized data access and connector-owned identifier quoting. Never build SQL values through string concatenation.
- Use streaming and bounded batches for data movement; do not load complete datasets into memory.
- Add unit tests for deterministic domain logic and integration tests using real supported database containers for connector behavior.
- Run the narrowest relevant tests first, then module build/type/lint checks. Report commands and failures honestly.
- Update the relevant `todos/phase-*/README.md` and `todos/README.md` only after acceptance criteria and tests pass.
- Do not mark a database or migration pair supported until the connector capability suite and end-to-end migration tests pass.

## Test mode and Docker databases

- Control test-mode database usage with the `TEST_MODE` environment variable (`true` or `false`, default `true`).
- When `TEST_MODE=true`, the entire system must operate in test mode and use **only Docker-managed databases** (started via the Compose `test` profile, e.g., `COMPOSE_PROFILES=test docker compose up -d`). Do not connect to host-installed or external customer databases in test mode.
- When `TEST_MODE=false`, do not start, require, or default to the Docker test databases (`test-postgres`, `test-mysql`, `test-mariadb`, `test-mongodb`, `test-redis`).
- All databases used for testing, integration suites, and test-mode verification must run inside Docker containers. Do not rely on unmanaged local database installations.

## Phase planning

- Each project phase is rooted at `todos/phase-NN-*/README.md`.
- Each phase folder contains multiple Markdown files: its `README.md` is the parent index and links every feature/task document in that phase.
- Organize implementation planning as **Feature → Task → Subtask checklist**. Each task describes the implementation approach, affected modules, tests, and a verifiable done condition.
- Every phase parent must include: what, how, why, architecture, build plan, feature links, testing, deployment, and work across all project folders.
- Every phase must account for work in `backend/`, `cli/`, `docs/`, `engine/`, `frontend/`, `desktop/`, and `todos/`.
- Keep `todos/README.md` as the master progress tracker and `ROADMAP.md` synchronized with phase ordering.
- Record hard feature prerequisites and parallel-safe work in `todos/dependent_features.md`; update it whenever a new hard dependency is introduced.
- Keep source-to-target pair dependencies visible in the dependency map and in the relevant feature task before parallel contributors start.
- Treat connector lists as a maintained coverage catalog, not a claim that the finite list exhausts every database ever made. Provide a documented extension path and compatibility rules for new systems.
