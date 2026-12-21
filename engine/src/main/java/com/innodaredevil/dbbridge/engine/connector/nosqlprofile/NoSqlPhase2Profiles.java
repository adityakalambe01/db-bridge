package com.innodaredevil.dbbridge.engine.connector.nosqlprofile;

import static com.innodaredevil.dbbridge.engine.connector.ConnectorFamily.DOCUMENT;
import static com.innodaredevil.dbbridge.engine.connector.ConnectorFamily.KEY_VALUE;
import static com.innodaredevil.dbbridge.engine.connector.ConnectorFamily.WIDE_COLUMN;
import static com.innodaredevil.dbbridge.engine.connector.nosqlprofile.NoSqlModelProfile.TestAccess.CLOUD_EMULATOR_OR_ACCOUNT;
import static com.innodaredevil.dbbridge.engine.connector.nosqlprofile.NoSqlModelProfile.TestAccess.DOCKER_OPEN_SOURCE;
import static com.innodaredevil.dbbridge.engine.connector.nosqlprofile.NoSqlModelProfile.TestAccess.EMBEDDED_LOCAL;
import static com.innodaredevil.dbbridge.engine.connector.nosqlprofile.NoSqlModelProfile.TestAccess.VENDOR_COMMERCIAL_ENV;

import com.innodaredevil.dbbridge.engine.connector.ConnectorFamily;
import com.innodaredevil.dbbridge.engine.connector.nosqlprofile.NoSqlModelProfile.TestAccess;
import java.util.List;

/**
 * NoSQL Phase 2 profiles: document and key-value providers.
 * Cloud API variants and multi-model products are kept as distinct profiles.
 */
final class NoSqlPhase2Profiles {
    private static final String PHASE = "NOSQL-P2";

    private NoSqlPhase2Profiles() {}

    static List<NoSqlModelProfile> entries() {
        return List.of(
            doc("arangodb-doc", "ArangoDB (Document)", DOCKER_OPEN_SOURCE, "arango-document",
                true, true, "Document profile only; graph collections are profiled separately",
                "Apache-2.0", List.of("Tracks _key/_rev revisions", "AQL cursor pagination")),
            doc("ravendb", "RavenDB", DOCKER_OPEN_SOURCE, "ravendb-http",
                true, true, "Revisions, attachments, and cluster change vectors require explicit policy",
                "MIT", List.of("Attachment storage policy required", "Index definitions are separate")),
            doc("documentdb", "Amazon DocumentDB", CLOUD_EMULATOR_OR_ACCOUNT, "mongodb-compatible",
                true, true, "MongoDB wire compatibility does not prove semantic equivalence",
                "Apache-2.0", List.of("Must test independently from MongoDB", "Different index/TTL limits")),
            doc("cosmosdb-nosql", "Azure Cosmos DB (NoSQL API)", CLOUD_EMULATOR_OR_ACCOUNT, "cosmos-sql",
                true, true, "Partition key and RU throttling govern scans and writes",
                "MIT", List.of("Requires partition key policy", "Separate from Mongo/Cassandra/Gremlin APIs")),
            doc("cosmosdb-mongo", "Azure Cosmos DB (Mongo API)", CLOUD_EMULATOR_OR_ACCOUNT, "cosmos-mongo",
                true, true, "Mongo wire API subset; validate unsupported operators independently",
                "MIT", List.of("RU throttling and shard-key constraints apply")),
            doc("cosmosdb-cassandra", "Azure Cosmos DB (Cassandra API)", CLOUD_EMULATOR_OR_ACCOUNT, "cosmos-cassandra",
                true, true, "CQL subset; track independently from Apache Cassandra",
                "MIT", List.of("RU rate limits and lightweight txn differences"), WIDE_COLUMN),
            doc("cosmosdb-gremlin", "Azure Cosmos DB (Gremlin API)", CLOUD_EMULATOR_OR_ACCOUNT, "cosmos-gremlin",
                false, true, "Graph API surface tracked separately from document APIs",
                "MIT", List.of("Partitioned graph vertex/edge semantics"), ConnectorFamily.GRAPH),
            doc("firestore", "Google Firestore", CLOUD_EMULATOR_OR_ACCOUNT, "firestore-grpc",
                true, true, "Subcollections and document references require explicit flattening/policy",
                "Apache-2.0", List.of("Emulator or GCP credentials required", "1 MiB document size limit")),
            doc("datastore", "Google Cloud Datastore", CLOUD_EMULATOR_OR_ACCOUNT, "datastore-grpc",
                false, true, "Ancestor keys and entity groups govern consistency",
                "Apache-2.0", List.of("Emulator or GCP credentials required", "Index YAML managed separately")),
            kv("scylladb-kv", "ScyllaDB (Document/KV API)", DOCKER_OPEN_SOURCE, "alternator-kv",
                true, true, "Alternator/KV profile kept distinct from ScyllaDB wide-column CQL profile",
                "Apache-2.0", List.of("DynamoDB-compatible surface tested independently")),
            kv("aerospike", "Aerospike", DOCKER_OPEN_SOURCE, "aerospike-native",
                true, true, "Namespace/set/bin model with native TTL and secondary index limits",
                "Apache-2.0", List.of("Avoid unbounded scans; use partition-aware queries")),
            kv("riak", "Riak KV", DOCKER_OPEN_SOURCE, "riak-protobuf",
                false, true, "Bucket types, siblings, and CRDTs need conflict resolution policy",
                "Apache-2.0", List.of("Eventual consistency and sibling conflicts possible")),
            kv("leveldb", "LevelDB", EMBEDDED_LOCAL, "embedded-kv",
                false, true, "Embedded byte-key store without native TTL or secondary indexes",
                "BSD-3-Clause", List.of("Local path policy enforced", "Binary key/value encoding policy required")),
            kv("rocksdb", "RocksDB", EMBEDDED_LOCAL, "embedded-lsm",
                false, true, "Column families and byte encodings must be mapped explicitly",
                "Apache-2.0", List.of("Local path policy enforced", "Range cursor scans only")),
            kv("berkeleydb", "Berkeley DB", VENDOR_COMMERCIAL_ENV, "je-kv",
                false, true, "License review required before bundling or redistribution",
                "AGPL-3.0 / Commercial", List.of("Manual license clearance required"))
        );
    }

    private static NoSqlModelProfile doc(
        String id, String name, TestAccess access, String api,
        boolean ttl, boolean cursor, String caveat, String license, List<String> limits
    ) {
        return doc(id, name, access, api, ttl, cursor, caveat, license, limits, DOCUMENT);
    }

    private static NoSqlModelProfile doc(
        String id, String name, TestAccess access, String api,
        boolean ttl, boolean cursor, String caveat, String license,
        List<String> limits, ConnectorFamily family
    ) {
        boolean needsPartition = id.startsWith("cosmosdb-");
        return new NoSqlModelProfile(
            id, name, PHASE, family, access, api,
            ttl, cursor, true, needsPartition, false, false,
            caveat, license, limits,
            needsPartition ? List.of("partition_key_policy") : List.of("id_and_revision_policy"));
    }

    private static NoSqlModelProfile kv(
        String id, String name, TestAccess access, String api,
        boolean ttl, boolean cursor, String caveat, String license, List<String> limits
    ) {
        return new NoSqlModelProfile(
            id, name, PHASE, KEY_VALUE, access, api,
            ttl, cursor, true, false, false, false,
            caveat, license, limits,
            List.of("key_encoding_and_collision_policy"));
    }
}
