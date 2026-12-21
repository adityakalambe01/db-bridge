package com.innodaredevil.dbbridge.engine.connector.nosqlp67.multi;

import java.util.List;
import java.util.Optional;

/**
 * Provider-specific native semantics for NoSQL Phase 7 multi-model and emerging databases.
 */
public final class Phase7MultiModelSemantics {
    private static final List<MultiModelProviderSemantics> ALL = List.of(
        new MultiModelProviderSemantics("surrealdb", "SurrealDB", "surrealql-multi",
            List.of("DOCUMENT", "GRAPH-SEPARATE", "KEY_VALUE"), "table:id record ID",
            "Strong within namespace/database", "Multi-statement ACID transactions", "Keyset record ID cursor",
            "SurrealQL HTTP/WS client", "2.x", "BSL-1.1", "Docker image surrealdb/surrealdb:v2"),
        new MultiModelProviderSemantics("fauna", "Fauna", "fql-v10-http",
            List.of("DOCUMENT", "RELATIONAL-STYLE"), "Collection + numeric ID",
            "Strict serializable", "Global ACID transactions", "Paginated cursor token",
            "Fauna JVM HTTP driver", "10.x", "Commercial", "Cloud account / verify lifecycle status"),
        new MultiModelProviderSemantics("ferretdb", "FerretDB", "mongodb-wire-postgres",
            List.of("DOCUMENT"), "_id (Mongo wire over PostgreSQL)",
            "PostgreSQL MVCC", "Single-doc atomic (subset)", "Ordered _id keyset cursor",
            "org.mongodb:mongodb-driver-sync", "5.x", "Apache-2.0", "Docker FerretDB + PostgreSQL"),
        new MultiModelProviderSemantics("orientdb", "OrientDB", "orient-document",
            List.of("DOCUMENT", "GRAPH-SEPARATE"), "@rid (cluster:pos)",
            "Strong per node / distributed quorum", "ACID per batch", "RID range cursor",
            "com.orientechnologies:orientdb-client", "3.2.x", "Apache-2.0", "Docker image orientdb:3.2"),
        new MultiModelProviderSemantics("arangodb-multi", "ArangoDB (Multi-Model)", "arango-multi",
            List.of("DOCUMENT-SEPARATE", "GRAPH-SEPARATE", "SEARCH-VIEW"), "collection/_key",
            "Strong within shard", "Explicit multi-collection txns", "AQL cursor batch",
            "com.arangodb:arangodb-java-driver", "7.12.x", "Apache-2.0", "Docker image arangodb:3.12"),
        new MultiModelProviderSemantics("foundationdb", "FoundationDB", "fdb-record-layer",
            List.of("KEY_VALUE", "RECORD-LAYER"), "Tuple subspace + primary key",
            "Strict serializable", "5-second bounded ACID txns", "Range scan continuation key",
            "org.foundationdb:fdb-java", "7.x", "Apache-2.0", "Docker image foundationdb/foundationdb"),
        new MultiModelProviderSemantics("ignite", "Apache Ignite", "ignite-thin-client",
            List.of("KEY_VALUE", "SQL-SEPARATE", "COMPUTE"), "Cache key / SQL PK",
            "Strong / transactional caches", "Two-phase commit", "Cache scan cursor",
            "org.apache.ignite:ignite-client", "2.x / 3.x", "Apache-2.0", "Docker image apacheignite/ignite"),
        new MultiModelProviderSemantics("cratedb", "CrateDB", "crate-pg-wire-doc",
            List.of("DOCUMENT", "SQL"), "_id / primary key",
            "Eventual on refresh", "No multi-row OLTP rollback", "Ordered PK keyset cursor",
            "org.postgresql:postgresql", "42.x", "Apache-2.0", "Docker image crate"),
        new MultiModelProviderSemantics("xtdb", "XTDB", "xtdb-bitemporal",
            List.of("DOCUMENT", "TEMPORAL"), "xt/id + valid-time/system-time",
            "Serializable snapshot (bitemporal)", "Tx-log atomic commits", "Valid-time snapshot cursor",
            "XTDB HTTP / PG wire", "2.x", "MIT", "Docker image ghcr.io/xtdb/xtdb"),
        new MultiModelProviderSemantics("terminusdb", "TerminusDB", "terminus-woql-http",
            List.of("DOCUMENT", "GRAPH", "VERSIONED"), "IRI / @id on branch commit",
            "Immutable commit snapshots", "Branch commit atomic", "WOQL paged offset/cursor",
            "TerminusDB HTTP/WOQL client", "11.x", "Apache-2.0", "Docker image terminusdb/terminusdb-server")
    );

    private Phase7MultiModelSemantics() {}

    public static List<MultiModelProviderSemantics> all() {
        return ALL;
    }

    public static Optional<MultiModelProviderSemantics> findById(String profileId) {
        if (profileId == null || profileId.isBlank()) {
            return Optional.empty();
        }
        return ALL.stream().filter(p -> p.profileId().equalsIgnoreCase(profileId)).findFirst();
    }
}
