# Feature 03 — Metadata, migration history and timing

**Status:** Ready for CI verification (Flyway V5 schema, lifecycle service/API, ETA estimator, H2/PostgreSQL-mode tests, backup/upgrade docs, and `PostgresMigrationHistoryIntegrationTest` complete; run `database-tests` CI job against live PostgreSQL to close)  
**Phase:** [Phase 03](README.md)

## Feature goal

Persist migration definitions, schemas, mapping versions, progress and outcomes in DB Bridge's internal Docker PostgreSQL database so users can review and report completed/failed runs.

## Task P03-F03-T01 — Design metadata schema and retention

**Implementation**

- Use Flyway versioned migrations for connection profile references, schema snapshots, migration definitions/config versions, job runs, per-entity progress, checkpoints, audit/activity events, validation results and report metadata.
- Store source/target identifiers and encrypted secret references only; never store actual source/target record contents in metadata PostgreSQL.
- Store schema metadata with tenant/owner access checks, capture time, provider/version, completeness, and schema fingerprint.
- Keep event/history data append-oriented. Define explicit operator retention/export/delete policy; no silent automatic deletion.
- Treat this as migration event/activity history and charts, not an AI conversation/transcript store.

**Subtasks**

- [x] Create schema migration(s), indexes, ownership constraints, and safe deletion rules.
- [x] Version migration config/mapping snapshots so old reports remain interpretable.
- [x] Store redacted lifecycle events and typed error codes; avoid raw SQL, row values or credentials.
- [x] Document backup requirements and schema upgrade strategy.

**Test**

- Test Flyway from empty metadata DB and from prior schema version.
- Verify schema snapshots, migration configurations, events and reports are permission-scoped.
- Assert serialized metadata/events contain no password, URI secret, or customer data.
- Test configured retention and explicit delete/export audit.

## Task P03-F03-T02 — Record migration lifecycle and elapsed duration

**Implementation**

- Persist state transitions and timestamps: created, queued, started, each phase/batch progress, validation started/completed, terminal completion/failure/cancellation.
- Record per-entity and overall counts: total when known, processed, succeeded, skipped, failed; unknown totals remain null/unknown, not zero.
- Store `startedAt`, `completedAt`, `durationMillis`, stage durations, connector/profile IDs, schema snapshot IDs, mapping revision, and validation status.
- Mark terminal success only after write completion and selected validation; distinguish completed-with-warnings from failed.

**Subtasks**

- [x] Implement transaction-safe state transition service and indexes for history queries.
- [x] Emit events after persisted state update to avoid client progress outrunning database.
- [x] Compute elapsed time from server timestamps with UTC and monotonic timers for stage measurement.
- [x] Add idempotent finalization for worker restart/retry.

**Test**

- Test every valid/invalid state transition and timestamp ordering.
- Verify crash/restart retains accurate partial state and final duration.
- Test time-zone conversion and unknown total/record count semantics.

## Task P03-F03-T03 — Estimate remaining time from real progress

**Implementation**

- Compute elapsed time and throughput from persisted processed records and observed recent rate.
- Estimate remaining time only when total is known and the sample is sufficient/stable; otherwise return unavailable with reason.
- Treat ETA as informational, recalculable, and not a promise. Do not hardcode dashboard metrics or persist guessed completion times as factual outcomes.

**Subtasks**

- [x] Define shared API timing DTO with elapsed, stage durations, throughput, ETA and confidence/availability.
- [x] Smooth noisy rate without hiding stalls or failures.
- [x] Ensure retries, pauses, and connector throttling are reflected in ETA.

**Test**

- Unit-test deterministic durations and estimates, unknown totals, zero progress, pause/resume, rate changes and completed jobs.
- Integration-test API responses against persisted job fixtures.

**Done when**

Users can review history, schema/mapping snapshots, outcomes, warnings and actual duration from internal metadata Postgres, with no customer rows stored there.
