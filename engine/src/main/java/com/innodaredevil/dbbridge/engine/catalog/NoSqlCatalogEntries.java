package com.innodaredevil.dbbridge.engine.catalog;

import static com.innodaredevil.dbbridge.engine.catalog.CatalogEntry.SupportStatus.CANDIDATE_PLANNED;
import static com.innodaredevil.dbbridge.engine.catalog.CatalogEntry.SupportStatus.IMPLEMENTED_CORE;
import static com.innodaredevil.dbbridge.engine.catalog.CatalogEntry.SupportStatus.REQUIRES_VENDOR_ENV;
import static com.innodaredevil.dbbridge.engine.catalog.CatalogEntry.Track.NOSQL;
import static com.innodaredevil.dbbridge.engine.connector.ConnectorFamily.DOCUMENT;
import static com.innodaredevil.dbbridge.engine.connector.ConnectorFamily.GRAPH;
import static com.innodaredevil.dbbridge.engine.connector.ConnectorFamily.KEY_VALUE;
import static com.innodaredevil.dbbridge.engine.connector.ConnectorFamily.SEARCH;
import static com.innodaredevil.dbbridge.engine.connector.ConnectorFamily.TIME_SERIES;
import static com.innodaredevil.dbbridge.engine.connector.ConnectorFamily.VECTOR;
import static com.innodaredevil.dbbridge.engine.connector.ConnectorFamily.WIDE_COLUMN;

import com.innodaredevil.dbbridge.engine.connector.ConnectorFamily;
import java.util.List;

/**
 * NoSQL connector coverage catalog covering Phases 1–7 and separately tracked vector candidates.
 */
final class NoSqlCatalogEntries {
    private NoSqlCatalogEntries() {}

    static List<CatalogEntry> entries() {
        return List.of(
            // NoSQL Phase 1 — Core
            ns("mongodb", "MongoDB", DOCUMENT, "NOSQL-P1", IMPLEMENTED_CORE, "mongodb-driver-sync",
                "Apache-2.0", "Core document connector implemented with BSON types and contract suite"),
            ns("redis", "Redis", KEY_VALUE, "NOSQL-P1", IMPLEMENTED_CORE, "lettuce-core",
                "MIT", "Core key-value connector implemented with TTL and cursor scan"),
            ns("cassandra", "Apache Cassandra", WIDE_COLUMN, "NOSQL-P1", IMPLEMENTED_CORE, "java-driver-core",
                "Apache-2.0", "Core wide-column connector implemented with partition metadata"),
            ns("couchdb", "Apache CouchDB", DOCUMENT, "NOSQL-P1", IMPLEMENTED_CORE, "HTTP/REST",
                "Apache-2.0", "Core document connector preserving revision semantics"),
            ns("dynamodb", "Amazon DynamoDB", KEY_VALUE, "NOSQL-P1", IMPLEMENTED_CORE, "aws-sdk-dynamodb",
                "Apache-2.0", "Core key-value/document connector using AWS SDK v2"),
            ns("couchbase", "Couchbase", DOCUMENT, "NOSQL-P1", IMPLEMENTED_CORE, "couchbase-java-client",
                "Apache-2.0", "Core document/KV connector implemented with bucket/scope/collection"),
            // NoSQL Phase 2 — Document & Key-Value
            ns("arangodb", "ArangoDB", DOCUMENT, "NOSQL-P2", CANDIDATE_PLANNED, "arangodb-java-driver",
                "Apache-2.0", "Multi-model document/graph profile planned"),
            ns("ravendb", "RavenDB", DOCUMENT, "NOSQL-P2", CANDIDATE_PLANNED, "ravendb-java-client",
                "MIT", "Document DB candidate awaiting contract suite"),
            ns("documentdb", "Amazon DocumentDB", DOCUMENT, "NOSQL-P2", REQUIRES_VENDOR_ENV, "mongodb-driver-sync",
                "Apache-2.0", "Must be tested independently from MongoDB for API differences"),
            ns("cosmosdb", "Azure Cosmos DB", DOCUMENT, "NOSQL-P2", REQUIRES_VENDOR_ENV, "azure-cosmos",
                "MIT", "Each API (NoSQL/Mongo/Cassandra/Gremlin) tracked as separate profile"),
            ns("firestore", "Google Firestore", DOCUMENT, "NOSQL-P2", REQUIRES_VENDOR_ENV, "google-cloud-firestore",
                "Apache-2.0", "Requires emulator or GCP auth environment"),
            ns("datastore", "Google Cloud Datastore", DOCUMENT, "NOSQL-P2", REQUIRES_VENDOR_ENV, "google-cloud-datastore",
                "Apache-2.0", "Requires emulator or GCP auth environment"),
            ns("scylladb", "ScyllaDB", WIDE_COLUMN, "NOSQL-P2", CANDIDATE_PLANNED, "scylla-java-driver",
                "Apache-2.0", "Wide-column API verified separately from Alternator/KV API"),
            ns("aerospike", "Aerospike", KEY_VALUE, "NOSQL-P2", CANDIDATE_PLANNED, "aerospike-client",
                "Apache-2.0", "Namespace/set/bin KV model requires separate mapping"),
            ns("riak", "Riak KV", KEY_VALUE, "NOSQL-P2", CANDIDATE_PLANNED, "riak-client",
                "Apache-2.0", "Bucket/type/CRDT KV semantics"),
            ns("leveldb", "LevelDB", KEY_VALUE, "NOSQL-P2", CANDIDATE_PLANNED, "JNI/Java wrapper",
                "BSD-3-Clause", "Embedded byte-key KV store"),
            ns("rocksdb", "RocksDB", KEY_VALUE, "NOSQL-P2", CANDIDATE_PLANNED, "rocksdbjni",
                "Apache-2.0", "Embedded LSM KV store with column families"),
            ns("berkeleydb", "Berkeley DB", KEY_VALUE, "NOSQL-P2", REQUIRES_VENDOR_ENV, "je",
                "AGPL-3.0/Commercial", "License review required before bundling"),
            // NoSQL Phase 3–5 — Graph, Search, Wide-column
            ns("neo4j", "Neo4j", GRAPH, "NOSQL-P3", CANDIDATE_PLANNED, "neo4j-java-driver",
                "Apache-2.0", "Property graph requiring vertex/edge identity policy"),
            ns("janusgraph", "JanusGraph", GRAPH, "NOSQL-P3", CANDIDATE_PLANNED, "gremlin-driver",
                "Apache-2.0", "Distributed graph over Gremlin"),
            ns("neptune", "Amazon Neptune", GRAPH, "NOSQL-P3", REQUIRES_VENDOR_ENV, "gremlin/bolt",
                "Apache-2.0", "Cloud graph requiring AWS environment"),
            ns("elasticsearch", "Elasticsearch", SEARCH, "NOSQL-P4", CANDIDATE_PLANNED, "elasticsearch-java",
                "Apache-2.0", "Search index needing analyzer/mapping policy"),
            ns("opensearch", "OpenSearch", SEARCH, "NOSQL-P4", CANDIDATE_PLANNED, "opensearch-java",
                "Apache-2.0", "Search index needing analyzer/mapping policy"),
            ns("solr", "Apache Solr", SEARCH, "NOSQL-P4", CANDIDATE_PLANNED, "solrj",
                "Apache-2.0", "Search collection needing schema.xml mapping"),
            ns("hbase", "Apache HBase", WIDE_COLUMN, "NOSQL-P5", CANDIDATE_PLANNED, "hbase-client",
                "Apache-2.0", "Column-family store requiring row-key design"),
            // NoSQL Phase 6–7 — Time-Series & Multi-model
            ns("victoria-metrics", "VictoriaMetrics", TIME_SERIES, "NOSQL-P6", CANDIDATE_PLANNED, "HTTP/PromQL",
                "Apache-2.0", "Time-series store with retention/label policies"),
            ns("orientdb", "OrientDB", GRAPH, "NOSQL-P7", CANDIDATE_PLANNED, "orientdb-client",
                "Apache-2.0", "Multi-model document/graph engine"),
            // Separately tracked vector candidates (not part of supplied Phases 2–7)
            ns("milvus", "Milvus", VECTOR, "VECTOR-BACKLOG", CANDIDATE_PLANNED, "milvus-sdk-java",
                "Apache-2.0", "Vector DB requiring dimension and distance-metric policy"),
            ns("qdrant", "Qdrant", VECTOR, "VECTOR-BACKLOG", CANDIDATE_PLANNED, "qdrant-client",
                "Apache-2.0", "Vector DB requiring collection vector-params policy"),
            ns("weaviate", "Weaviate", VECTOR, "VECTOR-BACKLOG", CANDIDATE_PLANNED, "weaviate-client",
                "MIT", "Vector DB requiring class/vectorizer policy"),
            ns("pgvector", "pgvector (PostgreSQL)", VECTOR, "VECTOR-BACKLOG", CANDIDATE_PLANNED, "pgJDBC",
                "PostgreSQL", "PostgreSQL extension requiring dimension/HNSW index policy"),
            ns("pinecone", "Pinecone", VECTOR, "VECTOR-BACKLOG", REQUIRES_VENDOR_ENV, "HTTP/gRPC",
                "Commercial", "Hosted vector DB requiring API key and region config")
        );
    }

    private static CatalogEntry ns(
        String id, String name, ConnectorFamily family, String phase,
        CatalogEntry.SupportStatus status, String driver, String license, String rationale
    ) {
        return new CatalogEntry(id, name, family, NOSQL, phase, status, driver, license, rationale);
    }
}
