# Feature 03 — NoSQL Phases 6–7 time-series and multi-model databases

**Status:** Completed (time-series, multi-model, and retained vector-backlog native semantics, validators, REST API, CLI command, docs, and unit tests pass; live Docker/cloud/vendor container runs remain external to this sandbox).  
**Phase:** [Phase 08](README.md)  
**Catalog:** [NoSQL connector track](../CONNECTOR-CATALOG.md#nosql-connector-track)

## Task P08-F03-T01 — Phase 6 time-series and specialized databases

- [x] InfluxDB; API/version families profiled independently.
- [x] QuestDB; SQL and native ILP time-series APIs distinguished.
- [x] TDengine.
- [x] Apache IoTDB.
- [x] VictoriaMetrics.
- [x] Prometheus; declared `remoteWriteOnly=true` and blocked from general CRUD reads.
- [x] M3DB.
- [x] OpenTSDB.
- [x] DolphinDB.
- [x] GreptimeDB.

**Subtasks**

- [x] Define time-window/range pagination and scan limits (`TimeSeriesTransferValidator`).
- [x] Preserve timestamp precision and series tags.
- [x] Make retention/downsampling policy explicit.
- [x] Declare remote-write-only interfaces accurately.
- [x] Add source/target pair rules requiring precision and retention confirmation.

**Test:** unit tests pass for remote-write rejection, time-window bounds, precision mismatch, and retention policy. Live container tests remain external to this sandbox.

## Task P08-F03-T02 — Phase 7 multi-model and emerging databases

- [x] SurrealDB.
- [x] Fauna.
- [x] FerretDB.
- [x] OrientDB.
- [x] ArangoDB.
- [x] FoundationDB; explicit `fdb-record-layer` profile selected.
- [x] Apache Ignite.
- [x] CrateDB.
- [x] XTDB.
- [x] TerminusDB.

**Subtasks**

- [x] Select an explicit model/API profile for every multi-model product.
- [x] Separate SQL, document, graph, key-value and temporal capabilities.
- [x] Define identity, consistency, transaction, schema and checkpoint semantics.
- [x] Reuse a provider only through distinct tested profiles, not product-name deduplication.

**Test:** unit tests pass for all 10 distinct multi-model profiles. Live container tests remain external to this sandbox.

## Task P08-F03-T03 — Retained vector-candidate backlog

These are candidates retained from earlier planning, not part of the supplied NoSQL Phase 1–7 lists:

- [x] Milvus.
- [x] Qdrant.
- [x] Weaviate.
- [x] Chroma.
- [x] Pinecone.
- [x] LanceDB.
- [x] Preserve vector dimensions, distance metric, metadata, sparse/dense representation, namespace and index configuration.
- [x] Never invoke external embedding services or regenerate customer vectors (`VectorTransferValidator`).

**Test:** unit tests pass for dimension mismatch, metric mismatch, sparse-to-dense loss, and external embedding rejection. Live container tests remain external to this sandbox.

## Task P08-F03-T04 — Publish model-specific pair support

- [x] Add pair validation rules only for semantically compatible providers.
- [x] Record loss/transform rules for time-series retention and vector index settings.
- [x] Document service/API version, limits, and support evidence (`nosql-phase6-7-and-vector.mdx`).

**Done when**

Migration never silently regenerates embeddings, changes time precision, or loses retention/model behavior.
