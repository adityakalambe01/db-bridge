package com.innodaredevil.dbbridge.engine.connector.nosqlp345.graph;

import java.util.List;
import java.util.Optional;

/**
 * Provider-specific native semantics for NoSQL Phase 3 graph databases.
 */
public final class Phase3GraphSemantics {
    private static final List<GraphProviderSemantics> ALL = List.of(
        new GraphProviderSemantics("neo4j", "Neo4j",
            "elementId (remap stable external key)", "elementId + type",
            "Multi-label nodes; single edge type", "Directed (source -> target)", true,
            "Reject or quarantine edges with missing endpoints", 1000,
            "org.neo4j.driver:neo4j-java-driver", "5.x", "GPL-3.0 / Apache-2.0 driver",
            "Docker image neo4j:5"),
        new GraphProviderSemantics("neptune-gremlin", "Amazon Neptune (Gremlin)",
            "String vertex ID", "String edge ID",
            "Single/multi-label via TinkerPop", "Directed (outV -> inV)", true,
            "Strict endpoint check prior to addE", 500,
            "org.apache.tinkerpop:gremlin-driver", "3.7.x", "Apache-2.0",
            "AWS Neptune cluster (Gremlin endpoint, IAM/VPC required)"),
        new GraphProviderSemantics("neptune-opencypher", "Amazon Neptune (OpenCypher)",
            "String ~id", "String ~id",
            "Multi-label nodes; single relationship type", "Directed", true,
            "Strict endpoint match required", 500,
            "org.neo4j.driver:neo4j-java-driver", "5.x", "Apache-2.0",
            "AWS Neptune cluster (OpenCypher Bolt endpoint)"),
        new GraphProviderSemantics("arangodb-graph", "ArangoDB (Graph)",
            "_id (collection/_key)", "_id (edge_collection/_key)",
            "Collection-based vertex/edge types", "Directed (_from -> _to)", true,
            "Validate _from/_to vertex existence", 1000,
            "com.arangodb:arangodb-java-driver", "7.12.x", "Apache-2.0",
            "Docker image arangodb:3.12"),
        new GraphProviderSemantics("janusgraph", "JanusGraph",
            "Long/custom ID (backend dependent)", "RelationIdentifier",
            "Schema-defined vertex/edge labels", "Directed / multi-edge", true,
            "Validate endpoints before edge commit", 500,
            "org.apache.tinkerpop:gremlin-driver", "3.7.x", "Apache-2.0",
            "Docker image janusgraph/janusgraph"),
        new GraphProviderSemantics("orientdb-graph", "OrientDB (Graph)",
            "@rid (cluster:pos)", "@rid or lightweight edge",
            "Class hierarchy (V/E subclasses)", "Directed (out -> in)", true,
            "Remap @rid via lookup map on import", 500,
            "com.orientechnologies:orientdb-client", "3.2.x", "Apache-2.0",
            "Docker image orientdb:3.2"),
        new GraphProviderSemantics("dgraph", "Dgraph",
            "UID (0x...) remap via xid", "Predicate edge + optional facets",
            "dgraph.type predicates", "Directed predicates", false,
            "Quarantine unresolved UID references", 1000,
            "io.dgraph:dgraph4j", "21.x", "Apache-2.0",
            "Docker image dgraph/standalone"),
        new GraphProviderSemantics("tigergraph", "TigerGraph",
            "Typed primary_id per vertex type", "Composite (from_id, to_id, discriminator)",
            "Schema-first vertex/edge types", "Directed or undirected (explicit)", true,
            "Reject dangling endpoints on RESTPP load", 1000,
            "RESTPP HTTP client", "3.x/4.x", "Commercial",
            "Manual TigerGraph vendor environment"),
        new GraphProviderSemantics("memgraph", "Memgraph",
            "Internal ID (remap external key)", "Internal edge ID",
            "Multi-label nodes; single edge type", "Directed", true,
            "Strict endpoint check prior to edge CREATE", 1000,
            "org.neo4j.driver:neo4j-java-driver", "5.x", "BSL-1.1 / Apache-2.0 driver",
            "Docker image memgraph/memgraph"),
        new GraphProviderSemantics("nebulagraph", "NebulaGraph",
            "FIXED_STRING or INT64 VID", "(src, dst, edge_type, rank)",
            "Schema-first tags and edge types", "Directed with rank for multi-edge", true,
            "Validate src/dst VIDs per space policy", 1000,
            "com.vesoft:client", "3.x", "Apache-2.0",
            "Docker compose NebulaGraph cluster"),
        new GraphProviderSemantics("hugegraph", "HugeGraph",
            "String/Number/UUID ID", "Composite edge ID",
            "Schema-first vertexLabel/edgeLabel", "Directed", true,
            "Labels and endpoints must exist before load", 500,
            "org.apache.hugegraph:hugegraph-client", "1.x", "Apache-2.0",
            "Docker image hugegraph/hugegraph"),
        new GraphProviderSemantics("surrealdb-graph", "SurrealDB (Graph)",
            "table:id record ID", "edge_table:id (in/out)",
            "Table name defines type", "Directed (in -> out via RELATE)", true,
            "Validate in/out record IDs exist", 1000,
            "SurrealQL HTTP/WS client", "2.x", "BSL-1.1",
            "Docker image surrealdb/surrealdb:v2")
    );

    private Phase3GraphSemantics() {}

    public static List<GraphProviderSemantics> all() {
        return ALL;
    }

    public static Optional<GraphProviderSemantics> findById(String profileId) {
        if (profileId == null || profileId.isBlank()) {
            return Optional.empty();
        }
        return ALL.stream().filter(p -> p.profileId().equalsIgnoreCase(profileId)).findFirst();
    }
}
