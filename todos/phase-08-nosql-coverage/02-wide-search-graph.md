# Feature 02 — Wide-column, search and graph providers

**Status:** Not started  
**Phase:** [Phase 08](README.md)

## Task P08-F02-T01 — Wide-column providers

Evaluate Cassandra, ScyllaDB, HBase, Google Bigtable, Accumulo and Cosmos Cassandra API separately.

**Subtasks**

- [ ] Model keyspaces/tables, partition keys, clustering keys, TTL, consistency, and paging.
- [ ] Require partition-aware query policy; do not allow unrestricted full scan by default.
- [ ] Implement bounded token/range scans with workload limits where supported.
- [ ] Add container/provider integration fixtures and error tests.

**Test**

Verify partition/clustering identity, paging state, TTL, consistency failures, permission errors, interruption and retry behavior.

## Task P08-F02-T02 — Search providers

Evaluate Elasticsearch, OpenSearch and Solr.

**Implementation**

Distinguish source documents from derived index state. Make mappings, analyzers, aliases, index settings, reindex strategy and version compatibility explicit. Never claim copying indexed documents preserves equivalent search behavior by default.

**Subtasks**

- [ ] Implement document/bulk API with partial failure parsing.
- [ ] Add mapping/settings export and explicit import policy.
- [ ] Add destructive-index replacement guard and alias cutover plan.

**Test**

Test analyzer/mapping compatibility, bulk failures, reindex, alias safety, pagination, authentication, rate limiting and rollback/cutover.

## Task P08-F02-T03 — Graph providers

Evaluate Neo4j, Memgraph, JanusGraph, Neptune query surfaces, Dgraph, TigerGraph, NebulaGraph, HugeGraph and graph modes in multi-model databases.

**Subtasks**

- [ ] Model vertex/edge IDs, labels/types, direction, properties and multi-edge behavior.
- [ ] Define traversal/export and parameterized query limits per provider.
- [ ] Preserve graph identity and detect dangling edges.
- [ ] Add supported graph-to-graph and graph-to-relational mapping policies.

**Test**

Test duplicate IDs, edge direction, multi-label/property values, dangling references, pagination, partial writes and validation.

**Done when**

Each family preserves its identity/relationship model or explicitly reports what cannot be represented.
