# Feature 01 — Connector SDK and registry

**Status:** In progress
**Phase:** [Phase 02](README.md)

## Feature goal

Allow new providers to register independently and report only capabilities they actually implement.

## Task P02-F01-T01 — Model connector families and capabilities

**Implementation**

- Define shared provider metadata: stable ID, display name, family, driver/version requirements, configuration schema, and capability set.
- Define separate SQL, document, key-value, wide-column, graph, search, time-series, and vector contracts when operations differ.
- Capability flags must include connection test, discovery, bounded read/write, schema DDL, indexes, transactions, bulk operations, checkpointing, and validation separately.
- Add safe typed errors with vendor code, retryability, and redacted detail; avoid logging connection URI or record values.

**Subtasks**

- [x] Define config types with secret references rather than serialized password fields.
- [x] Define reader/writer lifecycle, cancellation, timeout, resource closure, and batch boundaries.
- [x] Define provider identity/version compatibility metadata.

**Test**

- [x] Contract tests verify resource close on success/failure/cancel and typed error classification.
- [x] Reject contradictory capability declarations.
- [x] Serialization tests ensure secrets never appear in JSON, logs, or exception messages.

## Task P02-F01-T02 — Discover providers without orchestration changes

**Implementation**

- Use ServiceLoader or a documented dependency-injection registration mechanism.
- Validate duplicate IDs, missing metadata, invalid config schema, and capability implementations on startup.
- Expose registry lookup/list/query by family and capability.
- Keep vendor-specific branching inside provider/dialect implementation; orchestration uses interface/capability dispatch.

**Subtasks**

- [x] Add registry implementation and failure messages.
- [x] Add a test provider loaded through the same mechanism as production.
- [x] Add provider version and optional-driver packaging policy.

**Test**

- [x] Test successful discovery, duplicate IDs, missing provider, unsupported operation, and absent optional driver.
- [x] Add an architecture test that a test connector can register without edits to orchestration code.

## Task P02-F01-T03 — Create provider contract kit

**Subtasks**

- [x] Provide reusable test fixtures for connection test, discovery, bounded read/write, errors and cleanup.
- [x] Allow provider-specific overrides only where semantics genuinely differ.
- [x] Publish a connector development guide in `docs/`.

**Done when**

The registry can enumerate and validate a test provider and all core providers use the same contract suite.
