# MIG-02 — SQL to NoSQL

**Examples:** PostgreSQL/MySQL/SQLite -> MongoDB; later Redis or CouchDB only with explicit mapping semantics.

**Prerequisites:** `BASE-02` through `BASE-08`, relational source connector, and target NoSQL connector. Initial milestone should use MongoDB; do not force Redis into document semantics.

## Implementation tasks

- [ ] **SQLNoSQL-01 — Define target entity and document mapping.** Map tables to collections and columns to document fields. Support rename, exclusion, generated IDs, explicit conversion rules, and collection naming.
- [ ] **SQLNoSQL-02 — Define relationship policy per relation.** Offer reference, embed-one, embed-many, and junction/relationship collection options where appropriate. Require users to select strategy; do not auto-embed all foreign keys.
- [ ] **SQLNoSQL-03 — Plan bounded relationship loading.** Avoid N+1 queries with bounded/preloaded relation batches. Detect cycles, fan-out and document-size risk; require a policy when output may exceed target document constraints.
- [ ] **SQLNoSQL-04 — Convert relational types and keys.** Define stable identifier mapping, composite-key encoding, Decimal128/string choices, timestamps/timezones, binary, nulls, defaults, and generated values. Preserve source keys or persist an auditable key map when necessary.
- [ ] **SQLNoSQL-05 — Write documents safely.** Use bounded bulk writes, selected duplicate policy, deterministic `_id` strategy, and idempotent retry behavior. Do not partially report a bulk write as successful if individual operations failed.
- [ ] **SQLNoSQL-06 — Validate source-to-document result.** Validate source row coverage, mapped field values, relationship/reference integrity, embedded child counts, and skipped/excluded data with explicit reason codes.

## Tests

- Unit: one-to-one, one-to-many, many-to-many; embedded vs references; cycles; composite keys; missing/null; nested targets; key collisions.
- Integration: relational fixture -> MongoDB for each approved initial source; read back documents and verify identifiers, nested shape, values, and count.
- Limits: max document size, high fan-out, long strings, unsupported values, Mongo bulk partial failures.
- Recovery: rerun/resume an interrupted batch and verify no duplicate or missing documents.

## Acceptance criteria

- User-selected embedding/reference mapping is stored with migration version/configuration.
- Every excluded source column/relationship is visible in preview/report.
- No source rows are silently lost, and target-specific constraints are explained.
- Redis/CouchDB are not declared supported by this workflow until their key/document-specific policies and tests are separately designed.
