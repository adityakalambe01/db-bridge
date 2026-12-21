# Feature 01 — Relational mapping and relationship transformation

**Status:** Completed (unit tests passing)  
**Phase:** [Phase 04](README.md)

## Task P04-F01-T01 — Table, field and identifier mapping

**Implementation**

- Define versioned mappings from source schema/table/column to target database/collection/document path.
- Support rename, include/exclude, explicit type override, default handling and target ID choice.
- Preserve source primary keys as fields or create an auditable source-key-to-target-ID map.
- Validate names and mapping collisions before writes; never turn user field names into executable query fragments.

**Subtasks**

- [x] Add engine mapping model and validation.
- [x] Define deterministic ID strategy for scalar and composite source keys.
- [x] Add API DTOs and schema-compatibility check.
- [x] Show excluded columns and mapping warnings in preview.

**Test**

- Unit tests for mapping collisions, reserved field names, composite keys, excluded-field reporting and config versioning.
- Verify retries produce the same target IDs.

## Task P04-F01-T02 — Relationship policy and document planner

**Implementation**

- Support explicit `reference`, `embed-one`, `embed-many`, and junction/relationship-collection strategies where target supports them.
- Construct a relationship graph, detect cycles, estimate fan-out/document size, and require a user policy for unresolved relationships.
- Avoid N+1 reads using bounded preload/join or keyed batch lookups.
- Do not automatically embed all relationships.

**Subtasks**

- [x] Implement planner and relationship policy validation.
- [x] Define ordering for source reads and target writes.
- [x] Add warnings for duplicated embedded values and referential consistency changes.
- [x] Preserve mapping configuration with migration snapshot for resume.

**Test**

- Test 1:1, 1:N, M:N, cycles, missing referenced rows, composite keys, high fan-out and target document-size boundaries.
- Assert preview lists every relation without a strategy.

## Task P04-F01-T03 — SQL-to-key/value policy boundary

**Implementation**

- Do not reuse MongoDB embedding behavior for Redis/DynamoDB-style stores.
- Specify key namespace, key encoding, target value shape, TTL, and collision strategy as a separate model in later connector phases.

**Test**

- Compatibility planner rejects SQL-to-key/value when key/TTL policies are absent.
