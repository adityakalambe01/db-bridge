# MongoDB to Redis Cross-Family Semantics

## Required explicit policies

Before executing any MongoDB (`DOCUMENT`) -> Redis (`KEY_VALUE`) migration, `NoSqlPairCompatibilityPlanner` requires:

- `key_encoding`: prefix and deterministic key format (e.g. `sessions:<id>`).
- `ttl_policy`: explicit expiry in seconds or persistent (no expiry).
- `collision_policy`: `FAIL`, `SKIP`, or `UPSERT` behavior on existing Redis keys.

## Portable vs provider-specific metadata

- **Portable metadata:** keys without the `vendor.` prefix (e.g. `portable.source`).
- **Provider-specific metadata:** keys prefixed with `vendor.` (e.g. `vendor.rev`, `vendor.index`), reported as non-portable in previews and loss reports.

## Limitations

- MongoDB secondary indexes, schema validators, and transactions are not replicated to Redis.
- Redis keys are written as versioned `NonRelationalEnvelope` JSON strings via `NonRelationalEnvelopeCodec`.
- Verified via Docker Testcontainers in `MongoToRedisIntegrationTest` (MongoDB 7 -> Redis 7).
