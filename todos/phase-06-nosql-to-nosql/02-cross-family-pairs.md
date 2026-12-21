# Feature 02 — Cross-family NoSQL compatibility and migration

**Status:** Completed (envelope codec, pair compatibility planner, MongoDB->Redis cross-family Docker test, and semantics doc verified)  
**Phase:** [Phase 06](README.md)

## Task P06-F02-T01 — Define a non-relational envelope

**Implementation**

- Preserve nested values, source identity, binary, missing/null, TTL/expiry, revision, graph vertex/edge identity, vector dimensions/metrics, and vendor metadata when applicable.
- Use explicit tagged value types and versioned serialization; avoid flattening into columns by default.
- Maintain source provenance for reporting and idempotency.

**Subtasks**

- [x] Define model extensions by family without forcing irrelevant fields on all records.
- [x] Add round-trip serializer tests and compatibility policy.
- [x] Document which metadata is portable vs provider-specific.

## Task P06-F02-T02 — Build pair compatibility planner

**Implementation**

- Compute compatibility from source read + target write capabilities and model-specific transformation policies.
- Require explicit mapping for Redis key encoding/TTL, Cassandra partition and clustering keys, CouchDB revisions/attachments, graph identities/edges, search analyzers, time-series retention, vector dimensions/metrics.
- Return unsupported reason before any target write when policy is absent.

**Subtasks**

- [x] Define compatibility result: supported, restricted, needs user decision, unsupported.
- [x] Add provider-specific mapping hooks, not orchestration vendor `if` chains.
- [x] Emit loss report in preview and final job report.

## Task P06-F02-T03 — Add each supported cross-family pair separately

**Subtasks**

- [x] Select pair using connector coverage priority and reproducible test environment.
- [x] Write pair-specific source/target mapping and semantics document.
- [x] Add full integration tests for values, IDs, consistency, failures and validation.
- [x] Enable pair only after tests pass; otherwise show a clear unsupported message.

**Test**

No generic pair test can substitute for product-pair integration tests. Add interruption, partial writes, cancellation, limits, and resume tests for each advertised pair.
