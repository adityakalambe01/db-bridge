# Database connector coverage roadmap

This is the planning source of truth for the recommended SQL and NoSQL connector coverage. Providers are planned/candidate unless explicitly marked **provider verified**. Provider verification does not imply any source-target migration pair is supported. Promote a provider or source-target pair only after its connector, capability profile, documentation, and integration tests pass.

## How to read the phases

- SQL and NoSQL tracks proceed in parallel; “Phase 1” in each track means the core connector set, not a blocking dependency between SQL and NoSQL work.
- Project Phase 02 (connector platform) starts both MVP tracks. Project Phases 07 and 08 expand the SQL and NoSQL tracks.
- A database repeated across lists is one canonical provider with multiple capability profiles, not duplicate implementations. Examples: MongoDB is listed as both a NoSQL MVP and as a future NoSQL target in the SQL roadmap; ArangoDB is document and graph; ScyllaDB is a document/key-value track candidate and a wide-column database; ClickHouse, Druid, Pinot, InfluxDB and QuestDB have SQL and specialized data-model interfaces.
- Connector phases prioritize work. They do not mean every pairwise combination is supported or that each candidate can be tested using the same container.
- To handle products not yet listed, implement the public connector SDK and apply the [new-database intake process](#adding-a-database-not-listed).

## SQL connector track

### SQL Phase 1 — Core database support (MVP)

- PostgreSQL — provider verified on versions 15–19; migration-pair support not claimed.
- MySQL — provider verified for connection testing, discovery, bounded reads/writes, Unicode, duplicate-key handling, unsigned values, authorization errors, and MySQL-specific type metadata; migration-pair support not claimed.
- Microsoft SQL Server
- MariaDB
- SQLite — provider verified for connection testing, discovery, bounded reads/writes, dynamic values, foreign keys and busy errors; migration-pair support not claimed.

### SQL Phase 2 — Enterprise and distributed SQL

- Oracle Database
- IBM Db2
- SAP HANA
- SAP ASE
- Firebird
- CockroachDB
- TiDB
- YugabyteDB
- OceanBase

### SQL Phase 3 — Embedded, analytical, and cloud databases

- H2 Database
- HSQLDB
- Apache Derby
- DuckDB
- ClickHouse
- Snowflake
- Google BigQuery
- Amazon Redshift
- Azure Synapse Analytics
- Vertica
- Greenplum
- Apache Doris
- StarRocks
- SingleStore

### SQL Phase 4 — Advanced and specialized databases

- Informix
- Teradata
- NuoDB
- VoltDB
- Google Spanner
- Vitess
- Apache Pinot
- Apache Druid
- MonetDB
- Exasol
- TimescaleDB
- QuestDB
- InfluxDB
- Apache IoTDB
- TDengine

### SQL Phase 5 — Legacy and specialized database support

- OpenTSDB
- Ingres
- SAP MaxDB
- Actian Vector
- Raima Database Manager
- Actian Zen
- InterBase
- Mimer SQL
- Virtuoso
- Apache Ignite
- FoundationDB

### Additional SQL candidates retained from earlier planning

- Citus
- Apache Hive / HiveServer2
- Apache Impala
- Trino
- Presto
- Firebolt
- MotherDuck
- OpenEdge
- Percona Server for MySQL

## NoSQL connector track

### NoSQL Phase 1 — Core NoSQL database support (MVP)

- MongoDB
- Redis
- Apache Cassandra
- Apache CouchDB
- Amazon DynamoDB
- Couchbase

### NoSQL Phase 2 — Document and key-value databases

- ArangoDB (document profile; graph profile is also tracked in Phase 3)
- RavenDB
- Amazon DocumentDB (test compatibility independently from MongoDB)
- Azure Cosmos DB (treat each API as a separate provider/profile)
- Google Firestore
- Google Cloud Datastore
- ScyllaDB (record document/key-value APIs separately from its wide-column profile)
- Aerospike
- Riak KV
- LevelDB
- RocksDB
- Berkeley DB

### NoSQL Phase 3 — Graph databases

- Neo4j
- Amazon Neptune (Gremlin/OpenCypher surfaces are distinct profiles)
- ArangoDB
- JanusGraph
- OrientDB
- Dgraph
- TigerGraph
- Memgraph
- NebulaGraph
- HugeGraph
- SurrealDB

### NoSQL Phase 4 — Wide-column and distributed databases

- Apache HBase
- Google Bigtable
- Apache Accumulo
- ScyllaDB
- Apache Kudu
- Apache Ozone (evaluate its storage/object semantics before treating it as a database connector)

### NoSQL Phase 5 — Search and analytics databases

- Elasticsearch
- OpenSearch
- Apache Solr
- Vespa
- Meilisearch
- Typesense
- Manticore Search
- Apache Druid
- Apache Pinot
- ClickHouse

Search indexes may be derived data. Define whether documents, mappings, analyzers, aliases, index settings, and reindexing behavior are in scope.

### NoSQL Phase 6 — Time-series and specialized databases

- InfluxDB
- QuestDB
- TDengine
- Apache IoTDB
- VictoriaMetrics
- Prometheus (evaluate supported export/remote-write scope; it is not a general CRUD database)
- M3DB
- OpenTSDB
- DolphinDB
- GreptimeDB

### NoSQL Phase 7 — Multi-model and emerging databases

- SurrealDB
- Fauna
- FerretDB
- OrientDB
- ArangoDB
- FoundationDB (select a defined API/record layer)
- Apache Ignite
- CrateDB
- XTDB
- TerminusDB

### Vector database candidates retained from earlier planning

- Milvus
- Qdrant
- Weaviate
- Chroma
- Pinecone
- LanceDB

Vector migrations must define dimensions, distance metric, metadata, sparse/dense representation, namespace, and embedding ownership. Never regenerate embeddings or send records to an external embedding service implicitly.

### Additional NoSQL candidates retained from earlier planning

- Valkey
- etcd
- Hazelcast
- Apache Ignite (also in Phase 7)
- Memcached (ephemeral data; migration semantics are limited)
- MarkLogic
- Mimir/Cortex-compatible remote-write systems (potentially write-only)

## Connector capability requirements

For each provider, track these independently and truthfully:

- Connection test, authentication, TLS and destination validation.
- Database/namespace/schema/table/collection discovery.
- Field/column/type/constraint/index/relationship discovery where applicable.
- Bounded streaming/cursor reads and batch writes.
- DDL and type conversion capabilities.
- Transactions, conflict/idempotency behavior, checkpoints and safe resume.
- Validation and report support.
- Tested server/API/driver versions and known limitations.

Stable JDBC or native-driver connectivity is a starting point, not proof of migration support. Implement database-specific schema discovery, type conversion, migration, and validation; document unsupported features.

## Adding a database not listed

1. Add an intake item under the matching SQL/NoSQL phase; record vendor, deployment/API variants, data model, driver/license, version targets, test environment, and user demand.
2. Select the correct model family (relational, document, key-value, wide-column, graph, search, time-series, vector, or hybrid).
3. Implement an independent provider through the connector SDK; do not add a vendor branch to central orchestration.
4. Add connection, schema/profile discovery, bounded read/write, resource cleanup, safe errors, and provider contract tests.
5. Add a reproducible Testcontainers/vendor test environment. Label non-automated commercial tests as manual; do not report them as CI-verified.
6. Define which of SQL-to-SQL, SQL-to-NoSQL, NoSQL-to-SQL, and NoSQL-to-NoSQL are semantically valid. Explicitly reject unsupported directions.
7. Add one task and test suite per source-target pair, plus docs and UI/CLI registry entries.
8. Promote to supported only when capability claims and relevant pair tests pass.

## Pair coverage policy

Do not promise a full Cartesian product. Calculate source-target compatibility from declared capabilities and model-specific mapping policies. Label each pair **supported**, **supported with restrictions**, **requires user decisions**, or **unsupported**, with reasons. A successful connection alone never enables a pair.
