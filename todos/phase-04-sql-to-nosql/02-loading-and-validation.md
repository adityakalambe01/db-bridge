# Feature 02 — Document loading, validation and pair completion

**Status:** Not started  
**Phase:** [Phase 04](README.md)

## Task P04-F02-T01 — Transform and bulk-write documents

**Implementation**

- Transform relational row batches using the persisted mapping and relationship planner.
- Use bounded MongoDB bulk operations; define ordered/unordered write behavior and duplicate policy.
- Parse item-level failures from bulk responses. Distinguish succeeded, failed, skipped and retriable items.
- Make retries idempotent through deterministic identifiers/upsert policy; never report whole batch success when only some writes succeeded.

**Subtasks**

- [ ] Add BSON conversion for SQL scalars, decimals, temporal values, binary, nulls and large values.
- [ ] Add bulk writer backpressure and cancellation.
- [ ] Redact row values from exception/log output.
- [ ] Persist retry/checkpoint state only after committed writes.

**Test**

- Test partial bulk failure, duplicate IDs, size limits, connection interruption, cancellation and safe resume.
- Compare values after reading output back from MongoDB.

## Task P04-F02-T02 — Preview, validation and reporting

**Implementation**

- Provide dry-run mapping preview and transformed sample without target writes.
- Validate source rows against target docs: counts, mapped fields, key coverage, relationship references and embedded child totals.
- Report excluded fields, unsupported source constraints, size concerns and conversion warnings.

**Subtasks**

- [ ] Add validation levels and consistent report schema.
- [ ] Add JSON/CSV export with escaping and size bounds.
- [ ] Display the same report through API, CLI, web and Electron.

**Test**

- Assert dry run leaves target unchanged.
- Test incorrect counts, missing references, failed docs, conversions, report escaping and redaction.

## Task P04-F02-T03 — Complete each core SQL-to-Mongo pair

**Subtasks**

- [ ] PostgreSQL -> MongoDB container integration fixture.
- [ ] MySQL -> MongoDB container integration fixture.
- [ ] SQLite -> MongoDB fixture.
- [ ] For each: test mapped values/IDs, chosen relationship policy, validation, interruption/retry and docs.
- [ ] Enable UI/CLI pair only after that pair's test suite passes.

**Done when**

Every source field/relation is represented, explicitly excluded, or reported unsupported with user decision required.
