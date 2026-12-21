package com.innodaredevil.dbbridge.engine.connector.nosqlp67.vector;

import java.util.List;
import java.util.Optional;

/**
 * Provider-specific semantics for the retained vector-database candidate backlog.
 */
public final class VectorBacklogSemantics {
    private static final List<VectorProviderSemantics> ALL = List.of(
        new VectorProviderSemantics("milvus", "Milvus", true,
            "L2 / IP / COSINE / HAMMING / JACCARD", "Database / Collection / Partition",
            "HNSW / IVF_FLAT / DISKANN params preserved", "QueryIterator offset cursor",
            "io.milvus:milvus-sdk-java", "2.4.x", "Apache-2.0", "Docker compose milvusdb/milvus"),
        new VectorProviderSemantics("qdrant", "Qdrant", true,
            "Cosine / Euclid / Dot / Manhattan", "Collection / named vectors / shards",
            "HNSW m/ef_construct + quantization preserved", "Scroll API next_page_offset",
            "io.qdrant:client", "1.12.x", "Apache-2.0", "Docker image qdrant/qdrant"),
        new VectorProviderSemantics("weaviate", "Weaviate", true,
            "cosine / dot / l2-squared / hamming / manhattan", "Collection / tenant",
            "HNSW/flat config; disable vectorizer on import", "Cursor after UUID",
            "io.weaviate:client", "4.x", "BSD-3-Clause / MIT client", "Docker image semitechnologies/weaviate"),
        new VectorProviderSemantics("chroma", "Chroma", false,
            "l2 / ip / cosine", "Tenant / Database / Collection",
            "HNSW metadata; disable default embedding fn", "get with limit/offset",
            "Chroma HTTP client", "0.5.x+", "Apache-2.0", "Docker image chromadb/chroma"),
        new VectorProviderSemantics("pinecone", "Pinecone", true,
            "cosine / euclidean / dotproduct", "Index / Namespace",
            "Dense/sparse pod/serverless config", "listPaginated ID cursor + fetch",
            "io.pinecone:pinecone-client", "3.x", "Commercial", "Hosted Pinecone API key & region"),
        new VectorProviderSemantics("lancedb", "LanceDB", true,
            "L2 / Cosine / Dot", "Local directory / Table",
            "IVF_PQ / HNSW columnar Arrow index", "Arrow batch scan cursor",
            "LanceDB Arrow/Python/Rust bridge", "0.x", "Apache-2.0", "Local temp directory inside allowedRoot")
    );

    private VectorBacklogSemantics() {}

    public static List<VectorProviderSemantics> all() {
        return ALL;
    }

    public static Optional<VectorProviderSemantics> findById(String profileId) {
        if (profileId == null || profileId.isBlank()) {
            return Optional.empty();
        }
        return ALL.stream().filter(p -> p.profileId().equalsIgnoreCase(profileId)).findFirst();
    }
}
