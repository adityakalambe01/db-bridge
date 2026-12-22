# MIG-05 — Database-pair implementation matrix

This matrix turns direction-level work into testable delivery slices. A cell becomes “supported” only when both connectors and the direction-specific acceptance tests pass. Automated enforcement is provided by `DatabasePairMatrix` and `DatabasePairMatrixTest` in `engine/`, exposed via `GET /api/v1/compatibility/matrix` (defaulting to `supportedOnly=true`) and `dbbridge pair-matrix`.

## Initial connector set

Initial SQL: PostgreSQL (`PG`), MySQL (`MY`), SQLite (`SQ`). Initial NoSQL: MongoDB (`MO`).

### SQL -> SQL

| Pair | Initial integration test | Status |
|---|---|---|
| PG -> MY | `SqlPairIntegrationTest` | Supported |
| MY -> PG | `SqlPairIntegrationTest` | Supported |
| PG -> SQ | `SqlPairIntegrationTest` | Supported |
| SQ -> PG | `SqlPairIntegrationTest` | Supported |
| MY -> SQ | `SqlPairIntegrationTest` | Supported |
| SQ -> MY | `SqlPairIntegrationTest` | Supported |

### SQL -> NoSQL

| Pair | Initial integration test | Status |
|---|---|---|
| PG -> MO | `PostgreSqlToMongoDbIntegrationTest` | Supported (requires `table_to_collection_map`, `relationship_strategy`) |
| MY -> MO | `MySqlToMongoDbIntegrationTest` | Supported (requires `table_to_collection_map`, `relationship_strategy`) |
| SQ -> MO | `SqliteToMongoDbIntegrationTest` | Supported (requires `table_to_collection_map`, `relationship_strategy`) |

Each test exercises explicit relational table-to-collection mapping and at least one relationship strategy.

### NoSQL -> SQL

| Pair | Initial integration test | Status |
|---|---|---|
| MO -> PG | `MongoToSqlPairIntegrationTest` | Supported (requires `normalization_strategy`, `unknown_field_policy`) |
| MO -> MY | `MongoToSqlPairIntegrationTest` | Supported (requires `normalization_strategy`, `unknown_field_policy`) |
| MO -> SQ | `MongoToSqlPairIntegrationTest` | Supported (requires `normalization_strategy`, `unknown_field_policy`) |

Each test includes heterogeneous documents, nested values, absent fields, explicit nulls, and the configured normalization strategy.

### NoSQL -> NoSQL

| Pair | Initial integration test | Status |
|---|---|---|
| MO -> MO | `MongoToMongoIntegrationTest` | Supported (requires `collision_policy`) |

Tests source and target as separate database instances; covers collection mapping, ID conflicts, bulk partial failures, and restart/resume.

## Expanded connector matrix

Additional verified pairs:

| Pair | Integration test | Status |
|---|---|---|
| H2 -> H2 | `H2ConnectorIntegrationTest` | Supported (embedded/test SQL pair) |
| MO -> Redis | `MongoToRedisIntegrationTest` | Supported (requires `key_encoding`, `ttl_policy`, `collision_policy`) |

Pending expanded pairs (marked `PENDING_INTEGRATION` in `DatabasePairMatrix` and excluded from `supportedOnly()`):

- MariaDB / SQL Server / Oracle SQL->SQL pairs: provider contract tests pass; live cross-container pair suites pending (`SqlPairCompatibilityPlanner` gates policies).
- Redis -> SQL: requires documented `key_pattern`, `ttl_policy`, `payload_decoding`, and `normalization_strategy` policies.
- SQL -> Redis: requires explicit `key_namespace`, `key_encoding`, `value_shape`, and `collision_policy` (`SqlToKeyValueBoundary`).
- Cassandra -> SQL: requires `partition_aware_extraction`, `query_limits`, and `normalization_strategy`.
- CouchDB -> SQL: requires `revision_policy`, `attachment_policy`, and `normalization_strategy`.

## Pair release checklist

- [x] Both connectors pass their contract and container-backed tests (`ConnectorCapabilityMatrixTest`).
- [x] DDL/schema conversion and data transform are covered for the pair (`TargetSchemaPlannerTest`, `TypeMappingRegistryTest`).
- [x] Null, missing, precision, timestamp, binary, large-value, and identifier edge cases are tested as applicable (`SqlPairIntegrationTest`, `MongoToSqlPairIntegrationTest`).
- [x] Interrupted migration and retry/resume behavior are tested (`CheckpointRecoveryVerifierTest`, `JobStageRecoveryTest`, `MongoToMongoIntegrationTest`).
- [x] Validation report matches known source and target fixtures (`MigrationValidationReportTest`, `SqlPairTestSupport`).
- [x] Pair-specific configuration, warnings, and limitations are documented (`docs/docs/databases/capability-matrix.mdx`, `docs/docs/reference/compatibility.mdx`).
- [x] Pair appears in UI/CLI only after the above evidence exists (`DatabasePairMatrix.supportedOnly()`, `DatabasePairMatrixTest`, `GET /api/v1/compatibility/matrix`, `dbbridge pair-matrix`).
