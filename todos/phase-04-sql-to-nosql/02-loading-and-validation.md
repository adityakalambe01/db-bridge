# Feature 02 — Document loading, validation and pair completion

**Status:** Completed (unit tests and Docker-backed PostgreSQL/MySQL/SQLite -> MongoDB integration tests passed)  
**Phase:** [Phase 04](README.md)

## Task P04-F02-T01 — Transform and bulk-write documents

**Implementation**

- Transform relational row batches using the persisted mapping and relationship planner.
- Use bounded MongoDB bulk operations; define ordered/unordered write behavior and duplicate policy.
- Parse item-level failures from bulk responses. Distinguish succeeded, failed, skipped and retriable items.
- Make retries idempotent through deterministic identifiers/upsert policy; never report whole batch success when only some writes succeeded.

**Subtasks**

- [x] Add BSON conversion for SQL scalars, decimals, temporal values, binary, nulls and large values.
- [x] Add bulk writer backpressure and cancellation.
- [x] Redact row values from exception/log output.
- [x] Persist retry/checkpoint state only after committed writes.

**Test**

- Test partial bulk failure, duplicate IDs, size limits, connection interruption, cancellation and safe resume.
- Compare values after reading output back from MongoDB.

## Task P04-F02-T02 — Preview, validation and reporting

**Implementation**

- Provide dry-run mapping preview and transformed sample without target writes.
- Validate source rows against target docs: counts, mapped fields, key coverage, relationship references and embedded child totals.
- Report excluded fields, unsupported source constraints, size concerns and conversion warnings.

**Subtasks**

- [x] Add validation levels and consistent report schema.
- [x] Add JSON/CSV export with escaping and size bounds.
- [x] Display the same report through API, CLI, web and Electron.

**Test**

- Assert dry run leaves target unchanged.
- Test incorrect counts, missing references, failed docs, conversions, report escaping and redaction.

## Task P04-F02-T03 — Complete each core SQL-to-Mongo pair

**Subtasks**

- [x] PostgreSQL -> MongoDB container integration fixture.
- [x] MySQL -> MongoDB container integration fixture.
- [x] SQLite -> MongoDB fixture.
- [x] For each: test mapped values/IDs, chosen relationship policy, validation, interruption/retry and docs.
- [x] Enable UI/CLI pair only after that pair's test suite passes.

**Done when**

Every source field/relation is represented, explicitly excluded, or reported unsupported with user decision required.
