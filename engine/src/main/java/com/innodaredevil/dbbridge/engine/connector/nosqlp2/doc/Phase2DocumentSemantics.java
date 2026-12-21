package com.innodaredevil.dbbridge.engine.connector.nosqlp2.doc;

import java.util.List;
import java.util.Optional;

/**
 * Provider-specific native semantics for NoSQL Phase 2 document and multi-model providers.
 * Cloud API variants (Cosmos DB APIs, DocumentDB vs MongoDB) are modeled separately.
 */
public final class Phase2DocumentSemantics {
    private static final long MIB = 1024L * 1024L;

    private static final List<DocumentProviderSemantics> ALL = List.of(
        new DocumentProviderSemantics(
            "arangodb-doc", "ArangoDB (Document)",
            "_key", "_rev",
            "Arbitrary JSON nesting; graph _from/_to edges belong to arangodb-graph",
            "No native binary attachment blob API; require external_ref or inline_base64 policy",
            "Persistent, hash, geo, TTL, and ArangoSearch views migrated separately",
            "JSON Schema collection validation rules exported explicitly",
            "Strong within single shard; RocksDB transaction guarantees across collections",
            "Per-document error array in bulk import responses; partial writes possible",
            512L * MIB,
            "com.arangodb:arangodb-java-driver", "7.12.x", "Apache-2.0",
            "Docker image arangodb:3.12 (single-node or cluster)", 8529,
            List.of("host", "port", "database", "tls", "secretReference")),
        new DocumentProviderSemantics(
            "ravendb", "RavenDB",
            "@metadata.@id", "@metadata.@change-vector",
            "Nested JSON with @metadata envelope separated from user fields",
            "Native attachments require explicit copy, skip, or externalize policy",
            "Static/auto Map-Reduce indexes are derived state and not auto-copied as data",
            "No mandatory server-side schema; client/cluster validation rules explicit",
            "Cluster-wide ACID transactions for compare-exchange; node-local optimistic concurrency",
            "BulkInsert throws on conflict/timeout; partial flush requires resume checkpoint",
            128L * MIB,
            "net.ravendb:ravendb", "6.2.x", "MIT",
            "Docker image ravendb/ravendb:6.2 (unsecured test mode or self-signed TLS)", 8080,
            List.of("urls", "database", "tlsCertificateRef")),
        new DocumentProviderSemantics(
            "documentdb", "Amazon DocumentDB",
            "_id", "none (application-managed)",
            "BSON-like nesting; unsupported MongoDB operators must fail fast",
            "No GridFS semantic guarantee; require explicit attachment policy",
            "Subset of MongoDB index types and TTL precision limits",
            "Document validation differs from MongoDB; test independently",
            "Read-after-write on primary; eventual on read replicas",
            "Ordered/unordered bulk write errors differ from MongoDB server codes",
            16L * MIB,
            "org.mongodb:mongodb-driver-sync", "5.x", "Apache-2.0",
            "AWS DocumentDB cluster (VPC/TLS required; not equivalent to MongoDB container)", 27017,
            List.of("uri", "database", "tlsCaBundle", "replicaSet", "secretReference")),
        new DocumentProviderSemantics(
            "cosmosdb-nosql", "Azure Cosmos DB (NoSQL API)",
            "id", "_etag",
            "JSON nesting; partition key field required on every item",
            "Legacy attachments deprecated; store references explicitly",
            "Automatic indexing policy JSON managed per container",
            "Container-level partition key and unique key policy",
            "Five tunable consistency levels (Strong to Eventual)",
            "HTTP 429 RU throttling and per-item status codes in transactional batches",
            2L * MIB,
            "com.azure:azure-cosmos", "4.x", "MIT",
            "Azure Cosmos DB Linux emulator or Azure account", 443,
            List.of("endpoint", "database", "container", "partitionKeyPath", "secretReference")),
        new DocumentProviderSemantics(
            "cosmosdb-mongo", "Azure Cosmos DB (Mongo API)",
            "_id", "none (_etag not exposed on wire)",
            "Mongo wire subset; shard key immutable and required for sharded collections",
            "No parity guarantee for GridFS; explicit policy required",
            "Wildcard/compound index rules differ from native MongoDB",
            "Shard-key and RU-limit checks differ from MongoDB",
            "Account-configured Cosmos consistency level",
            "Error 16500 (RU rate-limit) requires backoff and retry",
            2L * MIB,
            "org.mongodb:mongodb-driver-sync", "5.x", "Apache-2.0",
            "Azure Cosmos DB Mongo API account or emulator", 10255,
            List.of("uri", "database", "shardKey", "tls", "secretReference")),
        new DocumentProviderSemantics(
            "firestore", "Google Firestore",
            "documentName", "updateTime",
            "Nested maps/arrays plus subcollections; document references need remapping",
            "Use Cloud Storage references; never inline multi-MB blobs silently",
            "Composite indexes declared in firestore.indexes.json",
            "Security rules not migrated automatically; validate separately",
            "Strong consistency with optimistic concurrency on updateTime",
            "Batch/BulkWriter reports per-write Status codes; max 500 ops per batch",
            1L * MIB,
            "com.google.cloud:google-cloud-firestore", "3.x", "Apache-2.0",
            "Firestore Emulator (Docker/gcloud) or GCP project credentials", 443,
            List.of("projectId", "databaseId", "emulatorHostOrCredentials")),
        new DocumentProviderSemantics(
            "datastore", "Google Cloud Datastore",
            "key (kind/name-or-id/ancestors)", "version",
            "Entity properties with ancestor-path hierarchy; embedded entities supported",
            "No native attachment store; exclude or externalize blobs explicitly",
            "Explicit index.yaml composite indexes required for queries",
            "Kind/namespace scoping enforced; indexed vs unindexed property flag preserved",
            "Strong consistency across queries and entity groups",
            "Commit returns mutation results; max 500 entities per commit",
            1L * MIB,
            "com.google.cloud:google-cloud-datastore", "2.x", "Apache-2.0",
            "Cloud Datastore Emulator or GCP project credentials", 443,
            List.of("projectId", "namespace", "emulatorHostOrCredentials"))
    );

    private Phase2DocumentSemantics() {}

    public static List<DocumentProviderSemantics> all() {
        return ALL;
    }

    public static Optional<DocumentProviderSemantics> findById(String profileId) {
        if (profileId == null || profileId.isBlank()) {
            return Optional.empty();
        }
        return ALL.stream().filter(p -> p.profileId().equalsIgnoreCase(profileId)).findFirst();
    }
}
