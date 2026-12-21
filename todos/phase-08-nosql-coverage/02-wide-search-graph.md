# Feature 02 — NoSQL Phases 3–5 graph, wide-column, search and analytics

**Status:** Completed (graph, wide-column, and search/analytics native semantics, validators, REST API, CLI command, docs, and unit tests pass; live Docker/cloud/vendor container runs remain external to this sandbox).  
**Phase:** [Phase 08](README.md)  
**Catalog:** [NoSQL connector track](../CONNECTOR-CATALOG.md#nosql-connector-track)

## Task P08-F02-T01 — Phase 3 graph databases

- [x] Neo4j.
- [x] Amazon Neptune; Gremlin and OpenCypher surfaces modeled as separate profiles.
- [x] ArangoDB graph profile; coordinated separately from document profile.
- [x] JanusGraph.
- [x] OrientDB.
- [x] Dgraph.
- [x] TigerGraph.
- [x] Memgraph.
- [x] NebulaGraph.
- [x] HugeGraph.
- [x] SurrealDB graph profile; distinct from multi-model profile.

Model vertex/edge IDs, labels/types, direction, properties, multi-edge behavior and dangling references (`Phase3GraphSemantics` + `GraphTransferValidator`).

**Test:** unit tests pass for duplicate IDs, edge direction, multi-edge support, dangling references, and traversal bounds. Live provider container tests remain pending.

## Task P08-F02-T02 — Phase 4 wide-column and distributed databases

- [x] Apache HBase.
- [x] Google Bigtable.
- [x] Apache Accumulo.
- [x] ScyllaDB wide-column profile; separate from document/key-value profile.
- [x] Apache Kudu.
- [x] Apache Ozone; marked `evaluationOnly=true` and blocked as a database connector.

Model partition/clustering keys, cell versions, TTL, consistency, paging and provider limits (`Phase4WideColumnSemantics` + `WideColumnScanGuard`). Unrestricted full scans are rejected by default.

**Test:** unit tests pass for partition-aware scan guard, Ozone rejection, and Accumulo visibility label enforcement. Live container tests remain pending.

## Task P08-F02-T03 — Phase 5 search and analytics databases

- [x] Elasticsearch.
- [x] OpenSearch.
- [x] Apache Solr.
- [x] Vespa.
- [x] Meilisearch.
- [x] Typesense.
- [x] Manticore Search.
- [x] Apache Druid search/analytics profile; coordinated with SQL profile.
- [x] Apache Pinot search/analytics profile; coordinated with SQL profile.
- [x] ClickHouse search/analytics profile; coordinated with SQL profile.

Distinguish source documents from derived index state (`Phase5SearchSemantics` + `SearchIndexPlanValidator`).

**Test:** unit tests pass for mapping/analyzer export, reindex policy, atomic alias cutover, and unstored-field warnings. Live container tests remain pending.

## Task P08-F02-T04 — Publish model-specific profiles and pairs

- [x] Record provider/API version, license, limits and tested environment.
- [x] Add individual capability profiles; do not infer support from protocol compatibility.
- [ ] Enable only semantically compatible directed pairs with live integration evidence.
- [x] Document data loss and derived-index behavior (`nosql-phase3-5-providers.mdx`).

**Done when**

Each Phase 3–5 provider has explicit support evidence and model identity is preserved or reported as unsupported.
