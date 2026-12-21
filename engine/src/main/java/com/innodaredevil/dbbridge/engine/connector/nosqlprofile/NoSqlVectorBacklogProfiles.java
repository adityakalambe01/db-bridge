package com.innodaredevil.dbbridge.engine.connector.nosqlprofile;

import static com.innodaredevil.dbbridge.engine.connector.ConnectorFamily.VECTOR;
import static com.innodaredevil.dbbridge.engine.connector.nosqlprofile.NoSqlModelProfile.TestAccess.CLOUD_EMULATOR_OR_ACCOUNT;
import static com.innodaredevil.dbbridge.engine.connector.nosqlprofile.NoSqlModelProfile.TestAccess.DOCKER_OPEN_SOURCE;
import static com.innodaredevil.dbbridge.engine.connector.nosqlprofile.NoSqlModelProfile.TestAccess.EMBEDDED_LOCAL;

import com.innodaredevil.dbbridge.engine.connector.nosqlprofile.NoSqlModelProfile.TestAccess;
import java.util.List;

/**
 * Retained vector-database candidate backlog (tracked separately from supplied NoSQL Phases 2–7).
 * Migrations must never regenerate embeddings or call external embedding services implicitly.
 */
final class NoSqlVectorBacklogProfiles {
    private static final String PHASE = "VECTOR-BACKLOG";
    private static final List<String> VECTOR_POLICIES = List.of("vector_metric_and_dimension_policy");

    private NoSqlVectorBacklogProfiles() {}

    static List<NoSqlModelProfile> entries() {
        return List.of(
            vector("milvus", "Milvus", DOCKER_OPEN_SOURCE, "milvus-grpc",
                "Preserve dense/sparse dimensions, metric type, partition, and index parameters",
                "Apache-2.0", List.of("Never regenerate embeddings implicitly")),
            vector("qdrant", "Qdrant", DOCKER_OPEN_SOURCE, "qdrant-grpc-rest",
                "Preserve named vectors, distance metric, payload schema, and shard config",
                "Apache-2.0", List.of("Scroll pagination with offset tokens")),
            vector("weaviate", "Weaviate", DOCKER_OPEN_SOURCE, "weaviate-grpc-rest",
                "Disable implicit vectorizer modules when importing existing customer vectors",
                "BSD-3-Clause (client MIT)", List.of("Do not send records to external embedding APIs")),
            vector("chroma", "Chroma", DOCKER_OPEN_SOURCE, "chroma-http",
                "Preserve exact embedding arrays, metadata types, and distance space",
                "Apache-2.0", List.of("Do not invoke default embedding functions during migration")),
            vector("pinecone", "Pinecone", CLOUD_EMULATOR_OR_ACCOUNT, "pinecone-grpc-rest",
                "Hosted vector DB; preserve namespaces, metadata, and sparse/dense values",
                "Commercial", List.of("Requires API key, region, and quota policy")),
            vector("lancedb", "LanceDB", EMBEDDED_LOCAL, "lancedb-arrow-local",
                "Embedded columnar vector store with Arrow/Lance format versioning",
                "Apache-2.0", List.of("Local path policy enforced", "Preserve vector dimension and index metadata"))
        );
    }

    private static NoSqlModelProfile vector(
        String id, String name, TestAccess access, String api,
        String caveat, String license, List<String> limits
    ) {
        return new NoSqlModelProfile(
            id, name, PHASE, VECTOR, access, api,
            false, true, true, false, false, true,
            caveat, license, limits, VECTOR_POLICIES);
    }
}
