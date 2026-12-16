# MIG-05 — Database-pair implementation matrix

This matrix turns direction-level work into testable delivery slices. A cell becomes “supported” only when both connectors and the direction-specific acceptance tests pass. The current matrix is entirely planned: no migration connector exists today.

## Initial connector set

Initial SQL: PostgreSQL (`PG`), MySQL (`MY`), SQLite (`SQ`). Initial NoSQL: MongoDB (`MO`).

### SQL -> SQL

| Pair | Initial integration test | Status |
|---|---|---|
| PG -> MY | Required | Not implemented |
| MY -> PG | Required | Not implemented |
| PG -> SQ | Required | Not implemented |
| SQ -> PG | Required | Not implemented |
| MY -> SQ | Required | Not implemented |
| SQ -> MY | Required | Not implemented |

### SQL -> NoSQL

| Pair | Initial integration test | Status |
|---|---|---|
| PG -> MO | Required | Not implemented |
| MY -> MO | Required | Not implemented |
| SQ -> MO | Required | Not implemented |

Each test must exercise explicit relational table-to-collection mapping and at least one relationship strategy.

### NoSQL -> SQL

| Pair | Initial integration test | Status |
|---|---|---|
| MO -> PG | Required | Not implemented |
| MO -> MY | Required | Not implemented |
| MO -> SQ | Required | Not implemented |

Each test must include heterogeneous documents, nested values, absent fields, explicit nulls, and the configured normalization strategy.

### NoSQL -> NoSQL

| Pair | Initial integration test | Status |
|---|---|---|
| MO -> MO | Required | Not implemented |

Test source and target as separate database instances; cover collection mapping, ID conflicts, bulk partial failures, and restart/resume. Do not treat same-server collection rename as equivalent to connector migration.

## Expanded connector matrix

After adding MariaDB, SQL Server, Oracle, Redis, Cassandra, or CouchDB:

- Add all applicable SQL pairs to SQL->SQL according to the supported driver/capabilities.
- Add document/key-value pairing tests only where source and target semantics are explicitly defined.
- Redis -> SQL requires a documented policy for Redis data types, key patterns, TTL, and payload decoding.
- Cassandra -> SQL requires partition-aware extraction and query limits.
- CouchDB -> SQL requires revision/attachment policy.
- SQL -> Redis requires an explicit key schema and collision/TTL policy; it is not a generic table-to-key conversion.
- Redis/Cassandra/CouchDB cross-pairs must each specify what is retained, transformed, or unsupported.

## Pair release checklist

- [ ] Both connectors pass their contract and container-backed tests.
- [ ] DDL/schema conversion and data transform are covered for the pair.
- [ ] Null, missing, precision, timestamp, binary, large-value, and identifier edge cases are tested as applicable.
- [ ] Interrupted migration and retry/resume behavior are tested.
- [ ] Validation report matches known source and target fixtures.
- [ ] Pair-specific configuration, warnings, and limitations are documented.
- [ ] Pair appears in UI/CLI only after the above evidence exists.
