# Feature 02 — Normalization, loading and SQL target pairs

**Status:** Not started  
**Phase:** [Phase 05](README.md)

## Task P05-F02-T01 — Implement nested normalization strategies

**Implementation**

- Offer target-supported strategies: JSON/JSONB column, flatten nested paths, child tables for arrays/objects, nullable union columns, or split entities.
- Require explicit choice for mixed shapes; show target DDL and cardinality effects in preview.
- Preserve original Mongo `_id` and stable map for split child rows.
- Infer relationships only with evidence or user confirmation.

**Subtasks**

- [ ] Define normalization config and target capability checks.
- [ ] Generate DDL with correct FK/key ordering and cycle behavior.
- [ ] Include field origin/source path metadata in generated mapping.

**Test**

- Verify nested object/array strategies across targets, parent-child keys, empty arrays, missing/null, and mixed schemas.
- Ensure every source path ends in a target mapping or explicit exclusion.

## Task P05-F02-T02 — Stream documents into SQL safely

**Implementation**

- Convert document batches through stored schema decisions and bind SQL values as parameters.
- Use explicit insert/upsert policy and preserve source IDs with uniqueness constraints.
- Quarantine or fail individual invalid records per selected policy; include safe source ID and reason, not sensitive values.
- Persist checkpoints only after target commit; resume with stable key ordering and idempotent write.

**Subtasks**

- [ ] Add PostgreSQL, MySQL and SQLite target writer support.
- [ ] Implement failure classification and bounded retry.
- [ ] Add count/key/value validation and conversion report.

**Test**

- Integration-test MongoDB -> each core SQL target with heterogeneous/nested fixtures.
- Test duplicate key, source cursor interruption, invalid target values, quarantine, cancellation and resume.

## Task P05-F02-T03 — Expose choices and reports

**Subtasks**

- [ ] API returns profile, warnings and decision-required fields before execution.
- [ ] CLI accepts versioned mapping config and prints machine-readable warnings.
- [ ] Web/Electron allow per-field strategy and show exact excluded/quarantined count.
- [ ] Docs describe inference coverage and tested target profiles.

**Done when**

Each target pair validates field/record coverage and no unseen/incompatible value is silently lost.
