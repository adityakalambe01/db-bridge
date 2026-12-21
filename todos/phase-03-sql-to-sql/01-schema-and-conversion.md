# Feature 01 — Canonical relational schema and conversion

**Status:** Complete (engine schema, type mapping, DDL planning, and P03-F02 SQL pair container coverage complete)  
**Phase:** [Phase 03](README.md)

## Task P03-F01-T01 — Canonical relational schema

**Implementation**

- Create immutable Java records/classes for database, namespace, table, column, native/logical type, nullability, default, generated behavior, primary/foreign keys, unique constraints, indexes, and relationships.
- Keep original vendor type and metadata when canonical fields are insufficient.
- Support composite keys and cyclic relationships; model relationship direction/cardinality explicitly.
- Keep engine types free of JDBC classes and Spring annotations.

**Subtasks**

- [x] Add schema validation invariants and stable serialization.
- [x] Define compatibility rules for schema snapshots.
- [x] Document canonical model and extension policy.

**Test**

- Round-trip representative PostgreSQL/MySQL/SQLite metadata, including composites, vendor extensions and nested/unsupported constructs.

## Task P03-F01-T02 — Type mapping and conversion warning model

**Implementation**

- Build a mapping registry keyed by source provider/native type and target provider.
- Define precision, scale, overflow, timezone, binary, arrays, JSON, boolean, generated identity and default semantics.
- Return structured outcomes (exact, compatible, lossy-confirmation-required, unsupported), not silent fallbacks.
- Require explicit policy for rounding/truncation/overflow/null/default behavior.

**Subtasks**

- [x] Implement core primitive and temporal conversion modules in small cohesive files.
- [x] Add configurable user override and record it in migration config snapshot.
- [x] Ensure unsupported source features remain visible in preview/report.

**Test**

- Table-driven type matrix; boundary/overflow/rounding tests; date/timezone edge cases; null and binary preservation.
- Assert unknown conversion cannot proceed as success without an explicit configured rule.

## Task P03-F01-T03 — Safe target schema planning

**Implementation**

- Generate a dialect-neutral DDL plan, then render with target-owned identifier quoting and supported syntax.
- Plan dependencies for tables/constraints/indexes; handle cycles through deferred constraints or explicit staging plan.
- Make target schema behavior explicit: fail-if-present, create, use-existing, or explicitly destructive replace (disabled by default).

**Test**

- Snapshot/execute DDL in target containers; test reserved identifiers, quotes, cycles, unsupported features and no destructive default.
