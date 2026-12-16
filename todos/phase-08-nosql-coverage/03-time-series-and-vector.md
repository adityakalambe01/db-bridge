# Feature 03 — NoSQL Phases 6–7 time-series and multi-model databases

**Status:** Not started  
**Phase:** [Phase 08](README.md)  
**Catalog:** [NoSQL connector track](../CONNECTOR-CATALOG.md#nosql-connector-track)

## Task P08-F03-T01 — Phase 6 time-series and specialized databases

- [ ] InfluxDB; profile API/version families independently.
- [ ] QuestDB; distinguish SQL and native time-series APIs.
- [ ] TDengine.
- [ ] Apache IoTDB.
- [ ] VictoriaMetrics.
- [ ] Prometheus; evaluate export/remote-write scope and do not claim general CRUD.
- [ ] M3DB.
- [ ] OpenTSDB.
- [ ] DolphinDB.
- [ ] GreptimeDB.

Model measurement/series identity, timestamp precision/timezone, tags/labels, fields, retention, downsampling and write ordering. Protocol write access is not proof of read/schema support.

**Subtasks**

- [ ] Define time-window/range pagination and scan limits.
- [ ] Preserve timestamp precision and series tags.
- [ ] Make retention/downsampling policy explicit.
- [ ] Declare remote-write-only interfaces accurately.
- [ ] Add source/target pair profiles only when both sides support the required operations.

**Test:** timestamp precision/timezones, duplicate points, ordering, retention, late data, pagination, write errors and consistency.

## Task P08-F03-T02 — Phase 7 multi-model and emerging databases

- [ ] SurrealDB.
- [ ] Fauna.
- [ ] FerretDB.
- [ ] OrientDB.
- [ ] ArangoDB.
- [ ] FoundationDB; select and document a concrete API/record layer.
- [ ] Apache Ignite.
- [ ] CrateDB.
- [ ] XTDB.
- [ ] TerminusDB.

**Subtasks**

- [ ] Select an explicit model/API profile for every multi-model product.
- [ ] Separate SQL, document, graph, key-value and temporal capabilities.
- [ ] Define identity, consistency, transaction, schema and checkpoint semantics.
- [ ] Reuse a provider only through distinct tested profiles, not product-name deduplication.

**Test:** model-specific discovery, identity, bounded reads/writes, conflicts, consistency, pagination, cancellation and recovery.

## Task P08-F03-T03 — Retained vector-candidate backlog

These are candidates retained from earlier planning, not part of the supplied NoSQL Phase 1–7 lists:

- [ ] Milvus.
- [ ] Qdrant.
- [ ] Weaviate.
- [ ] Chroma.
- [ ] Pinecone.
- [ ] LanceDB.
- [ ] Preserve vector dimensions, distance metric, metadata, sparse/dense representation, namespace and index configuration.
- [ ] Never invoke external embedding services or regenerate customer vectors.

**Test:** exact vector values/dimensions, metric mismatch, metadata, IDs, pagination, rate limits, partial failures and comparable search behavior.

## Task P08-F03-T04 — Publish model-specific pair support

- [ ] Add pair tests only for semantically compatible providers.
- [ ] Record loss/transform rules for time-series retention and vector index settings.
- [ ] Document service/API version, limits, and support evidence.

**Done when**

Migration never silently regenerates embeddings, changes time precision, or loses retention/model behavior.
