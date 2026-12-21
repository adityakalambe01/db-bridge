# MIG-04 — NoSQL to NoSQL

**Examples:** MongoDB -> MongoDB initially; later document/key-value combinations only after source and target semantics are documented.

**Prerequisites:** `BASE-02` through `BASE-08` and source/target connectors with compatible read/write capability.

## Implementation tasks

- [x] **NoSQLNoSQL-01 — Define database-neutral document/record envelope.** Preserve nested structures, missing vs null, binary values, IDs, source metadata, TTL/expiry, and vendor extensions without imposing relational tables.
- [x] **NoSQLNoSQL-02 — Define collection/key mapping.** Map database, namespace, collection, or key-prefix rules. Validate names and prevent accidental overwrite of unrelated target data.
- [x] **NoSQLNoSQL-03 — Provide transform policies.** Support field rename, include/exclude, nested paths, ID remapping, type conversion, and explicit handling for target-only/source-only fields.
- [x] **NoSQLNoSQL-04 — Implement bounded cursor-to-bulk pipeline.** Preserve ordering only when required/configured; apply backpressure, partial-write reporting, idempotency, and retry limits.
- [x] **NoSQLNoSQL-05 — Preserve database-specific semantics.** Define per-connector handling for MongoDB ObjectId/indexes, Redis key types/TTL, Cassandra partition keys/TTL, and CouchDB revisions/attachments. Mark unsupported features in preview.
- [x] **NoSQLNoSQL-06 — Validate and resume.** Verify record coverage, identifiers, selected field hashes, TTL policy, and target conflicts. Persist safe source cursor/checkpoint and target idempotency strategy.

## Tests

- Unit: arbitrary nested payload, binary, null/missing, IDs, collision strategy, mapping filters, TTL/revision policy.
- Integration: MongoDB -> MongoDB; verify indexes only if explicitly in scope, BSON values, duplicate policies, and restart behavior.
- Per additional pair: add dedicated fixture and semantic tests; do not infer support from a shared interface.
- Failure: cursor invalidation, network reconnect, partial bulk failure, conflict and permission errors.

## Acceptance criteria

- MongoDB -> MongoDB is tested as an actual copy with explicit database/collection and overwrite policies.
- Cross-vendor NoSQL pairs are listed only after model-specific behavior has test evidence.
- Unsupported database semantics are surfaced and never silently lost.
