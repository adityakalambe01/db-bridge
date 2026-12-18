# Feature 03 — Connection management and schema discovery

**Status:** Complete
**Phase:** [Phase 02](README.md)

## Task P02-F03-T01 — Secure connection configuration and persistence

**Implementation**

- Let users create named connection profiles in the web and Electron apps. A migration selects one profile as **source** and another as **target**; do not assume the internal metadata PostgreSQL is either endpoint.
- Support two input modes: parsed connection string/URI and structured fields. Normalize both into a validated connector-specific config; redact credentials when parsing, displaying errors, or logging.
- Structured fields include provider/database type, display name, host, port, database/catalog, SQL schema where applicable, username, password/secret reference, auth method, connect/read timeout, and optional driver parameters.
- Model TLS/SSL and session SQL modes per provider. Offer connector-supported options such as disable/prefer/require/verify-CA/verify-full only where that driver defines them; do not send one database's `sql_mode` setting to another provider.
- Define source and target separately in migration config and validate both before schema discovery or migration.
- Define DTOs that exclude stored passwords on reads and accept secret references or write-only secret updates.
- Persist connection metadata with owner/permissions and encrypted secret material only after credential encryption is implemented in the security phase.
- Validate database family, URL/scheme, host, port, TLS options, parameters and timeouts. Avoid arbitrary destination access and DNS-rebinding/SSRF paths.
- Do not allow arbitrary user SQL in discovery APIs; provider owns metadata operations.

**Subtasks**

- [x] Add URI parsing that handles escaped credentials, options, IPv6 hosts and provider-specific query parameters; never persist/display a raw secret-bearing URI.
- [x] Add structured host/port/database/user/password/TLS/auth/session-mode forms with provider-specific validation.
- [x] Add clear source/target profile selection and connection test from Web and Desktop; show which side failed without exposing secret values.
- [x] Add Compose-network documentation (`host.docker.internal` or a Docker network alias where required); container `localhost` is not automatically the user's host database.
- [x] Add validation and redaction at DTO, service and logging boundaries.
- [x] Add runtime DNS resolution, destination allowlist, and private-address/ReDoS-safe blocking for remote connectors.
- [x] Add CRUD/test connection use cases with ownership checks.
- [x] Document least-privilege source read and target write accounts.
- [x] Keep `.env.example` limited to Docker/internal metadata configuration. Never put customer source/target hostnames or credentials in the project `.env`.
- [x] Use internal Docker PostgreSQL only for DB Bridge metadata; customer source and target are two distinct, user-selected connections tested and accessed by connector providers.

**Test**

- Verify no credentials appear in JSON, logs, error traces, URLs, audit output, or frontend.
- Test both URI and structured config for each core provider, including equivalent normalized configs.
- Test malformed/secret-bearing URI redaction, invalid host/port/database, unsupported TLS/SQL modes, unauthorized access, blocked addresses, timeout, wrong password and TLS verification failure.
- Verify source and target may point at two different database services and are tested independently.
- Verify Compose's `POSTGRES_*` config is used only for the DB Bridge metadata store and never silently reused as the migration source/target.

**Verified progress**

- [x] Connection API integration covers structured and URI SQLite profiles, CRUD/test, two independent endpoints, bounded discovery, persisted snapshots, authentication, and rejected sensitive options.
- [x] API integration tests exercise PostgreSQL with a read-only account, MySQL, and MongoDB; raw passwords are not returned in profile or discovery responses.

## Task P02-F03-T02 — Schema discovery use case/API

**Implementation**

- Call provider discovery through engine application services; persist or version schema snapshots with connection identity and time.
- Store profile metadata and schema snapshots in the internal PostgreSQL metadata database; keep actual source/target records out of metadata storage.
- Persist only encrypted credentials or external secret references with connection metadata; do not copy source/target table data into metadata PostgreSQL.
- Expose namespace/entity/field/relationship metadata and sampling confidence as stable API DTOs.
- Return explicit partial discovery warnings and avoid blocking indefinitely on slow catalogs.

**Subtasks**

- [x] Add connection test and discover-schema endpoints with validation and OpenAPI.
- [x] Add pagination/limits for large metadata responses.
- [x] Add typed error responses for timeout, insufficient privileges, and unsupported operation.

**Test**

- API integration tests against each core provider, including a least-privilege account.
- Test partial discovery, large schema limits, auth, errors, and DTO compatibility.

**Verified progress**

- [x] Live API discovery is covered for SQLite, PostgreSQL, MySQL, and MongoDB; PostgreSQL uses a read-only account.
- [x] The API test verifies a result limit and the MongoDB nested-field profiling warning; discovery snapshots are retrievable.

## Task P02-F03-T03 — Real client discovery flows

**Subtasks**

- [x] Web: add/edit/test connection and browse live discovered schema.
- [x] CLI: `connectors list`, `connection test`, and `schema inspect`.
- [x] Desktop: expose same functionality through API; validate preload messages.
- [x] Do not render connector statuses or schemas from hard-coded fixtures outside tests.

**Test**

- Playwright and CLI integration tests connect to test databases, inspect expected schema, and assert secrets remain masked.

**Verified progress**

- [x] CLI integration tests connect to a temporary SQLite database, inspect its live schema, and reject a secret-bearing URI without echoing the secret.
- [x] Playwright opens the real Next connection page and verifies create, test, and live discovery interactions.
- [x] Electron preload/security tests verify all connection IPC channels and reject invalid credentials and unsupported payload fields.
