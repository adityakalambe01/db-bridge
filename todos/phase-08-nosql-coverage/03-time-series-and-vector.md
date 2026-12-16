# Feature 03 — Time-series and vector providers

**Status:** Not started  
**Phase:** [Phase 08](README.md)

## Task P08-F03-T01 — Time-series providers

Evaluate InfluxDB API/version families, VictoriaMetrics, QuestDB, OpenTSDB, Apache IoTDB and remote-write compatibility. Treat TimescaleDB as a PostgreSQL extension profile with hypertable/retention caveats.

**Implementation**

Model measurement/series identity, timestamp precision/timezone, tags/labels, fields, retention, downsampling and write ordering. Do not equate protocol write access with read/schema support.

**Subtasks**

- [ ] Define time-window/range pagination and scan limits.
- [ ] Preserve timestamp precision and series tags.
- [ ] Make retention/downsampling policy explicit.
- [ ] Add source/target pair profile only when both sides support needed operations.

**Test**

Test timestamp precision/timezones, duplicate points, ordering, retention, late data, pagination, write errors and consistency.

## Task P08-F03-T02 — Vector providers

Evaluate Milvus, Qdrant, Weaviate, Chroma, Pinecone, Vespa and LanceDB.

**Implementation**

Model collection/namespace, vector dimension, dense/sparse values, distance metric, metadata/payload, IDs and index configuration. Preserve existing embeddings only; do not invoke external embedding services or regenerate customer vectors.

**Subtasks**

- [ ] Validate dimension and metric compatibility before migration.
- [ ] Define payload/filter mapping and index rebuild behavior.
- [ ] Require explicit policy for quantization, sparse vectors and unsupported index settings.
- [ ] Add cost/request limits for hosted APIs.

**Test**

Test exact vector values/dimensions, metric mismatch, metadata, IDs, pagination, rate limits, partial failures and search-result behavior where comparable.

## Task P08-F03-T03 — Publish model-specific pair support

**Subtasks**

- [ ] Add pair tests only for semantically compatible providers.
- [ ] Record loss/transform rules for time-series retention and vector index settings.
- [ ] Mark remote-write-only interfaces as write-only where applicable.

**Done when**

Migration never silently regenerates embeddings, changes time precision, or loses retention/metric behavior.
