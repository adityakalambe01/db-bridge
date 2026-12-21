package com.innodaredevil.dbbridge.engine.connector.nosqlprofile;

import static com.innodaredevil.dbbridge.engine.connector.ConnectorFamily.GRAPH;
import static com.innodaredevil.dbbridge.engine.connector.nosqlprofile.NoSqlModelProfile.TestAccess.CLOUD_EMULATOR_OR_ACCOUNT;
import static com.innodaredevil.dbbridge.engine.connector.nosqlprofile.NoSqlModelProfile.TestAccess.DOCKER_OPEN_SOURCE;
import static com.innodaredevil.dbbridge.engine.connector.nosqlprofile.NoSqlModelProfile.TestAccess.VENDOR_COMMERCIAL_ENV;

import com.innodaredevil.dbbridge.engine.connector.nosqlprofile.NoSqlModelProfile.TestAccess;
import java.util.List;

/**
 * NoSQL Phase 3 graph database profiles.
 * Vertex/edge IDs, labels, direction, multi-edge semantics, and dangling references
 * must be modeled explicitly.
 */
final class NoSqlPhase3GraphProfiles {
    private static final String PHASE = "NOSQL-P3";
    private static final List<String> GRAPH_POLICIES = List.of("edge_direction_and_dangling_ref_policy");

    private NoSqlPhase3GraphProfiles() {}

    static List<NoSqlModelProfile> entries() {
        return List.of(
            graph("neo4j", "Neo4j", DOCKER_OPEN_SOURCE, "bolt-cypher",
                "Property graph requiring explicit node/relationship identity policy",
                "GPL-3.0 / Commercial (driver Apache-2.0)",
                List.of("Parameterized Cypher traversal limits required", "Multi-label nodes supported")),
            graph("neptune-gremlin", "Amazon Neptune (Gremlin)", CLOUD_EMULATOR_OR_ACCOUNT, "gremlin-tinkerpop",
                "Gremlin surface profiled separately from Neptune OpenCypher",
                "Apache-2.0",
                List.of("Requires AWS IAM/VPC test environment", "TinkerPop version compatibility checked")),
            graph("neptune-opencypher", "Amazon Neptune (OpenCypher)", CLOUD_EMULATOR_OR_ACCOUNT, "bolt-opencypher",
                "OpenCypher surface profiled separately from Neptune Gremlin",
                "Apache-2.0",
                List.of("Requires AWS IAM/VPC test environment", "Subset of Cypher clauses")),
            graph("arangodb-graph", "ArangoDB (Graph)", DOCKER_OPEN_SOURCE, "arango-graph",
                "Graph profile distinct from ArangoDB document profile",
                "Apache-2.0",
                List.of("Edge collections store _from/_to vertex references")),
            graph("janusgraph", "JanusGraph", DOCKER_OPEN_SOURCE, "gremlin-tinkerpop",
                "Distributed graph over pluggable storage and index backends",
                "Apache-2.0",
                List.of("Schema/index backend behavior varies by deployment")),
            graph("orientdb-graph", "OrientDB (Graph)", DOCKER_OPEN_SOURCE, "orient-graph",
                "Graph profile distinct from OrientDB multi-model/document profile",
                "Apache-2.0",
                List.of("Cluster/record IDs (@rid) change on target import")),
            graph("dgraph", "Dgraph", DOCKER_OPEN_SOURCE, "dql-grpc",
                "Predicate/UID graph model; UIDs require remapping on migration",
                "Apache-2.0",
                List.of("Facets on edges require explicit mapping")),
            graph("tigergraph", "TigerGraph", VENDOR_COMMERCIAL_ENV, "gsql-rest",
                "Typed vertex/edge schema with GSQL query surface",
                "Commercial (Community edition limits)",
                List.of("Batch loading via RESTPP staging endpoints")),
            graph("memgraph", "Memgraph", DOCKER_OPEN_SOURCE, "bolt-cypher",
                "In-memory Bolt/Cypher graph; test independently from Neo4j",
                "BSL-1.1 (driver Apache-2.0)",
                List.of("Memory bounds govern batch sizing")),
            graph("nebulagraph", "NebulaGraph", DOCKER_OPEN_SOURCE, "ngql-native",
                "Typed space/tag/edge-type schema with vertex ID hash policy",
                "Apache-2.0",
                List.of("Requires fixed-string or int64 VID policy")),
            graph("hugegraph", "HugeGraph", DOCKER_OPEN_SOURCE, "hugegraph-rest",
                "Property graph with REST/Gremlin APIs and schema-first labels",
                "Apache-2.0",
                List.of("Vertex/edge labels must exist before loading")),
            graph("surrealdb-graph", "SurrealDB (Graph)", DOCKER_OPEN_SOURCE, "surrealql-graph",
                "RELATE edge profile distinct from SurrealDB multi-model profile",
                "BSL-1.1",
                List.of("Record IDs encode table:id pairs"))
        );
    }

    private static NoSqlModelProfile graph(
        String id, String name, TestAccess access, String api,
        String caveat, String license, List<String> limits
    ) {
        return new NoSqlModelProfile(
            id, name, PHASE, GRAPH, access, api,
            false, true, true, false, false, false,
            caveat, license, limits, GRAPH_POLICIES);
    }
}
