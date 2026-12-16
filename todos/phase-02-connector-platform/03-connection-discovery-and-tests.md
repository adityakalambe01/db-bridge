# Feature 03 — Connection management and schema discovery

**Status:** Not started  
**Phase:** [Phase 02](README.md)

## Task P02-F03-T01 — Secure connection configuration and persistence

**Implementation**

- Define source/target connection DTOs that exclude stored passwords on reads and accept secret references or write-only secret updates.
- Persist connection metadata with owner/permissions and encrypted secret material only after credential encryption is implemented in the security phase.
- Validate database family, URL/scheme, host, port, TLS options, parameters and timeouts. Avoid arbitrary destination access and DNS-rebinding/SSRF paths.
- Do not allow arbitrary user SQL in discovery APIs; provider owns metadata operations.

**Subtasks**

- [ ] Add validation and redaction at DTO, service and logging boundaries.
- [ ] Add CRUD/test connection use cases with ownership checks.
- [ ] Document least-privilege source read and target write accounts.

**Test**

- Verify no credentials appear in JSON, logs, error traces, URLs, audit output, or frontend.
- Test malformed config, unauthorized access, blocked addresses, connection timeout, wrong password and TLS verification failure.

## Task P02-F03-T02 — Schema discovery use case/API

**Implementation**

- Call provider discovery through engine application services; persist or version schema snapshots with connection identity and time.
- Expose namespace/entity/field/relationship metadata and sampling confidence as stable API DTOs.
- Return explicit partial discovery warnings and avoid blocking indefinitely on slow catalogs.

**Subtasks**

- [ ] Add connection test and discover-schema endpoints with validation and OpenAPI.
- [ ] Add pagination/limits for large metadata responses.
- [ ] Add typed error responses for timeout, insufficient privileges, and unsupported operation.

**Test**

- API integration tests against each core provider, including a least-privilege account.
- Test partial discovery, large schema limits, auth, errors, and DTO compatibility.

## Task P02-F03-T03 — Real client discovery flows

**Subtasks**

- [ ] Web: add/edit/test connection and browse live discovered schema.
- [ ] CLI: `connectors list`, `connection test`, and `schema inspect`.
- [ ] Desktop: expose same functionality through API; validate preload messages.
- [ ] Do not render connector statuses or schemas from hard-coded fixtures outside tests.

**Test**

- Playwright and CLI integration tests connect to test databases, inspect expected schema, and assert secrets remain masked.
