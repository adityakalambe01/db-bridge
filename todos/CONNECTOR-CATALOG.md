# SQL and NoSQL connector coverage catalog

This is the maintained planning catalog for connector development. It is intentionally broad and **not a claim that the current product supports these systems**. All entries begin as planned; move a product to supported only after its connector and relevant migration pairs pass integration tests.

## Connector tiers

- **Core:** initial migration MVP, highest priority.
- **Extended:** broad production coverage after core migration directions work.
- **Community/enterprise-specific:** implement through the connector SDK where licensing, access to test environments, protocols, or customer demand justify it.

Connector capability is per product and operation: discovery, read, write, schema DDL, indexes/constraints, transactions, safe retry/resume, and validation are independently verified.

## SQL systems

### Core relational

- PostgreSQL — Core
- MySQL — Core
- SQLite — Core
- MariaDB — Extended
- Microsoft SQL Server — Extended
- Oracle Database — Extended

### Open-source, embedded, and compatible relational systems

- CockroachDB
- YugabyteDB
- TiDB
- Citus
- Greenplum
- Percona Server for MySQL
- Firebird
- H2
- HSQLDB
- Apache Derby
- DuckDB
- MonetDB
- VoltDB
- SingleStore

### Commercial relational and enterprise systems

- IBM Db2
- SAP HANA
- SAP ASE / Sybase ASE
- Teradata
- Vertica
- Informix
- Actian Ingres
- OpenEdge

### Analytical SQL, data warehouse, and query engines

- Snowflake
- Google BigQuery
- Amazon Redshift
- Databricks SQL
- Azure Synapse Analytics
- ClickHouse
- Trino
- Presto
- Apache Hive / HiveServer2
- Apache Impala
- Apache Druid SQL
- Apache Doris
- StarRocks
- Firebolt
- MotherDuck
- QuestDB

### Generic SQL access

- A generic JDBC connector is a separate task, not a promise that all JDBC databases behave alike. It may provide explicitly limited metadata and row read/write using configured SQL only; DDL, type mapping, transactions, and resume require a dialect/capability profile.
- A future connector SDK may allow third-party JDBC/ODBC connectors. ODBC support requires native-driver packaging and platform-specific testing.

## NoSQL and non-relational systems

### Document and multi-model databases

- MongoDB — Core
- CouchDB — Extended
- Couchbase
- Amazon DocumentDB (compatibility must be tested separately)
- Azure Cosmos DB (each API is a distinct connector)
- RavenDB
- ArangoDB (document/graph model)
- OrientDB (document/graph model)
- MarkLogic
- Firestore
- Google Cloud Datastore / Datastore mode

### Key-value and in-memory stores

- Redis — Extended
- Valkey
- Amazon DynamoDB
- Aerospike
- Riak KV
- etcd
- FoundationDB (record layer/API choice must be specified)
- Hazelcast
- Apache Ignite
- Memcached (migration semantics are limited and ephemeral)

### Wide-column and column-family stores

- Apache Cassandra — Extended
- ScyllaDB
- Apache HBase
- Google Cloud Bigtable
- Apache Accumulo
- Azure Cosmos DB Cassandra API

### Search and indexing stores

- Elasticsearch
- OpenSearch
- Apache Solr

Search indexes are often derived data rather than authoritative records; migration must define whether documents, mappings, analyzers, and index settings are in scope.

### Graph databases

- Neo4j
- Memgraph
- JanusGraph
- Amazon Neptune (Gremlin/OpenCypher are distinct query surfaces)
- Dgraph
- TigerGraph
- NebulaGraph
- HugeGraph

Graph migrations must preserve vertex/edge identity, labels/types, properties, and direction. Relational edge-table conversion is a separate mapping policy.

### Time-series and telemetry databases

- InfluxDB (version/API variants require distinct verification)
- VictoriaMetrics
- QuestDB
- OpenTSDB
- Apache IoTDB
- Mimir/Cortex-compatible remote-write systems (write-only or protocol-limited behavior must be explicit)

TimescaleDB is PostgreSQL-based and should be tested as a PostgreSQL extension profile, not assumed identical for hypertables, compression, and retention policies.

### Vector databases

- Milvus
- Qdrant
- Weaviate
- Chroma
- Pinecone
- Vespa
- LanceDB

Vector migrations must define vector dimensions, distance metric, metadata, sparse/dense representation, namespaces/collections, and embedding ownership. The platform must not regenerate embeddings or send records to an external embedding service unless a separate explicit feature is approved.

## How to add any database not listed

1. Open a connector-intake task in the appropriate coverage phase; record vendor, deployment variants, protocol/driver, license, version targets, and test environment.
2. Classify data model and semantics (relational, document, key-value, wide-column, graph, search, time-series, vector, or hybrid).
3. Implement an engine connector provider and capability declaration; do not add vendor branching to migration orchestration.
4. Add connection, discovery, bounded read/write, error, resource cleanup, and contract tests.
5. Add Testcontainers or a documented reproducible vendor test suite. Where a legal/private image cannot be automated, label checks manual and do not claim those versions CI-tested.
6. Define mappings for all four migration directions that are semantically meaningful; explicitly reject unsupported pair directions/features.
7. Add pair integration tests, security review (network destinations, auth, TLS, query safety), docs, and UI/CLI registry entries.
8. Promote to supported only after tests pass against a published connector capability profile.

## Pair coverage policy

Do not promise a full Cartesian product of connectors. For every registered source-target pair, evaluate model/capability compatibility. The system should list either supported with a tested profile, supported with restrictions and explicit warnings, or unsupported with a useful reason. Never enable a pair just because both connectors can connect.
