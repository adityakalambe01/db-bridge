# MIG-03 — NoSQL to SQL

**Examples:** MongoDB -> PostgreSQL/MySQL/SQLite; Redis, Cassandra, and CouchDB require source-specific extraction rules.

**Prerequisites:** canonical schema and inference (`BASE-02`, `BASE-05`), source NoSQL connector, target SQL connector, streaming pipeline, and validation.

## Implementation tasks

- [ ] **NoSQLSQL-01 — Discover heterogeneous shapes.** Support configurable full scan vs bounded sampling, nested paths, arrays, missing fields, explicit nulls, and inference confidence/provenance. Warn that samples may not reveal rare document shapes.
- [ ] **NoSQLSQL-02 — Offer normalization strategies.** For nested objects/arrays support JSON/JSONB field, flatten, child table, or split-entity mapping as target allows. Require explicit mapping where inference is ambiguous.
- [ ] **NoSQLSQL-03 — Infer safe SQL types.** Merge observed types conservatively; define policies for integer/decimal conflicts, strings/numbers, mixed arrays, dates, ObjectIds, binary, booleans, and null/missing. Never narrow values based solely on a small sample without warning.
- [ ] **NoSQLSQL-04 — Generate relational keys/relationships.** Preserve source document IDs in a unique key column or mapping table. Infer relationships only when reliable evidence exists; label inference confidence and allow user override.
- [ ] **NoSQLSQL-05 — Handle evolving shape.** Configure behavior for new fields seen after discovery: fail, JSON fallback, nullable-column expansion only before load, or quarantine. Do not silently discard unseen fields.
- [ ] **NoSQLSQL-06 — Load and validate.** Stream source documents, transform with bounded memory, insert/upsert using stable source IDs, validate document/row counts, field values, nested-data mapping, and quarantined records.
- [ ] **NoSQLSQL-07 — Define key-value and wide-column policies.** For Redis define key type/TTL/payload representation; Cassandra define partition and clustering keys; CouchDB define revision/attachment handling. Keep these out of the MongoDB strategy unless semantics are explicitly shared.

## Tests

- Unit: heterogeneous documents, field absent vs null, nested arrays/objects, mixed numeric types, arrays of mixed structures, date and timezone inference, ObjectId, binary.
- Integration: MongoDB -> each approved SQL target with heterogeneous fixtures and nested mapping choices.
- Evolution: introduce previously unseen field/type between discovery and copy; verify selected configured behavior.
- Failure/recovery: malformed document, invalid target row, interrupted cursor, duplicate IDs, resume without duplications.

## Acceptance criteria

- Preview identifies inference method, sample/full-scan coverage, confidence, and unresolved mapping decisions.
- Every source field is mapped, stored in a raw/JSON field, or explicitly marked excluded with user consent.
- Mapping is deterministic and persisted so a resumed run uses the same schema decisions.
