# Feature 01 — MongoDB document-to-document migration

**Status:** Completed (unit tests, preview/validator/API, and two-container MongoDB integration test passed)  
**Phase:** [Phase 06](README.md)

## Task P06-F01-T01 — Define document copy configuration

**Implementation**

- Map source database/collection to target database/collection with include/exclude, rename/filter, ID policy and target collision behavior.
- Preserve BSON/ObjectId, nested document, array, binary, explicit null, and missing field semantics.
- Decide explicitly whether indexes, validators, collection options and capped/clustered settings are included.

**Subtasks**

- [x] Version copy configuration and validate names/options.
- [x] Preview target collection and overwrite behavior.
- [x] Report source-only metadata that is not copied.

**Test**

- Unit tests for mapping conflicts, IDs, filter and metadata policy.

## Task P06-F01-T02 — Implement cursor-to-bulk copy and resume

**Implementation**

- Use bounded Mongo cursor and bulk writer with backpressure.
- Define stable checkpoint from source key/order; document weak consistency if concurrent updates are not captured.
- Implement deterministic ID upsert/conflict behavior and parse partial bulk failures.
- Keep credentials and record bodies out of logs.

**Subtasks**

- [x] Add batch-size/time/concurrency limits.
- [x] Close cursor on cancellation and failed target.
- [x] Save checkpoint only after target write result is confirmed.

**Test**

- Use separate MongoDB source/target instances; test types, collisions, partial bulk failure, cursor interruption, retries and no duplicate on resume.
- Test concurrent source mutation behavior and report limitations accurately.

## Task P06-F01-T03 — Add validation and client exposure

**Subtasks**

- [x] Validate counts, IDs and selected field hashes.
- [x] API/CLI/web/desktop expose only implemented document-copy options.
- [x] Add docs with collection/index/consistency limitations.

**Done when**

The same MongoDB-to-MongoDB job can preview, execute, resume and validate with separately deployed source and target services.
