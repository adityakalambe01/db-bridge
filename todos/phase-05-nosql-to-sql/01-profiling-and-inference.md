# Feature 01 — Document profiling and schema inference

**Status:** Completed (unit tests and snapshot/CLI verification passing)  
**Phase:** [Phase 05](README.md)

## Task P05-F01-T01 — Profile heterogeneous document shapes

**Implementation**

- Scan a configured sample, stratified sample where possible, or full collection with cursor; record scan count, completion status and limits.
- Collect observed path/type/null/missing/array-shape frequencies and retain source field metadata.
- Mark sampled inference as approximate and include confidence/coverage in schema preview.
- Bound scan time, memory, document size and concurrency.

**Subtasks**

- [x] Define profile data model and versioning.
- [x] Implement Mongo cursor profile with cancellation and timeout.
- [x] Persist profile provenance and migration association.
- [x] Add UI/CLI summary of incomplete scans and unseen-shape risk.

**Test**

- Fixtures with heterogeneous docs, rare fields, absent vs null values, nested arrays, malformed docs and large collection cursor.
- Assert bounded batches and correct profile counts/coverage.

## Task P05-F01-T02 — Infer types conservatively

**Implementation**

- Merge observed values conservatively; map mixed numeric widths to safe wider type or JSON/string policy with explicit warning.
- Preserve ObjectId, Decimal128, dates/timezones, binary, nested documents and arrays as typed metadata.
- Require a user choice where target cannot represent all observed values or the evidence is insufficient.

**Subtasks**

- [x] Define inference lattice and conflict results.
- [x] Add target-specific available type choices.
- [x] Persist selected inference/mapping so resume never silently re-infers differently.

**Test**

- Type lattice tests for int/long/decimal/string conflicts, temporal values, mixed arrays, null/missing and nested types.
- Verify no unsafe narrowing and no loss without explicit approval.

## Task P05-F01-T03 — Detect shape evolution

**Implementation**

- During copy, compare records to the stored profile and define policy: fail job, quarantine record, or store unknown values in an explicitly selected JSON field.
- Do not silently drop newly observed fields.

**Test**

- Add a field/type after profile and assert exact configured response and report.
