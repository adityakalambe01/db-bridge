# Feature 02 — NoSQL Phases 3–5 graph, wide-column, search and analytics

**Status:** Not started  
**Phase:** [Phase 08](README.md)  
**Catalog:** [NoSQL connector track](../CONNECTOR-CATALOG.md#nosql-connector-track)

## Task P08-F02-T01 — Phase 3 graph databases

- [ ] Neo4j.
- [ ] Amazon Neptune; treat Gremlin and OpenCypher surfaces as separate profiles.
- [ ] ArangoDB graph profile; coordinate its document profile independently.
- [ ] JanusGraph.
- [ ] OrientDB.
- [ ] Dgraph.
- [ ] TigerGraph.
- [ ] Memgraph.
- [ ] NebulaGraph.
- [ ] HugeGraph.
- [ ] SurrealDB graph profile; keep multi-model profile distinct.

Model vertex/edge IDs, labels/types, direction, properties, multi-edge behavior and dangling references. Define parameterized traversal/export limits and graph-to-graph/relational mapping policies.

**Test:** duplicate IDs, edge direction, multi-label/property values, dangling references, paging, partial writes and validation.

## Task P08-F02-T02 — Phase 4 wide-column and distributed databases

- [ ] Apache HBase.
- [ ] Google Bigtable.
- [ ] Apache Accumulo.
- [ ] ScyllaDB wide-column profile; separate from its document/key-value profile.
- [ ] Apache Kudu.
- [ ] Apache Ozone; assess whether a database connector is technically applicable before implementation.

Model partition/clustering keys, cell versions, TTL, consistency, paging and provider limits. Require partition-aware query policies; do not allow unrestricted full scans by default.

**Test:** identity, paging state, TTL, consistency/permission failures, interruption, retries and scan limits.

## Task P08-F02-T03 — Phase 5 search and analytics databases

- [ ] Elasticsearch.
- [ ] OpenSearch.
- [ ] Apache Solr.
- [ ] Vespa.
- [ ] Meilisearch.
- [ ] Typesense.
- [ ] Manticore Search.
- [ ] Apache Druid search/analytics profile; coordinate its SQL profile separately.
- [ ] Apache Pinot search/analytics profile; coordinate its SQL profile separately.
- [ ] ClickHouse search/analytics profile; coordinate its SQL profile separately.

Distinguish source documents from derived index state. Make mappings, analyzers, aliases, index settings, ingestion and reindexing explicit; copying documents does not prove equivalent search behavior.

**Test:** mapping/analyzer compatibility, bulk failures, reindex, alias safety, pagination, auth, rate limiting and rollback/cutover.

## Task P08-F02-T04 — Publish model-specific profiles and pairs

- [ ] Record provider/API version, license, limits and tested environment.
- [ ] Add individual capability profiles; do not infer support from protocol compatibility.
- [ ] Enable only semantically compatible directed pairs with integration evidence.
- [ ] Document data loss and derived-index behavior.

**Done when**

Each Phase 3–5 provider has explicit support evidence and model identity is preserved or reported as unsupported.
