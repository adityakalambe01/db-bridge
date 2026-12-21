package com.innodaredevil.dbbridge.engine.connector.nosqlprofile;

import static com.innodaredevil.dbbridge.engine.connector.ConnectorFamily.DOCUMENT;
import static com.innodaredevil.dbbridge.engine.connector.ConnectorFamily.KEY_VALUE;
import static com.innodaredevil.dbbridge.engine.connector.ConnectorFamily.TIME_SERIES;
import static com.innodaredevil.dbbridge.engine.connector.nosqlprofile.NoSqlModelProfile.TestAccess.CLOUD_EMULATOR_OR_ACCOUNT;
import static com.innodaredevil.dbbridge.engine.connector.nosqlprofile.NoSqlModelProfile.TestAccess.DOCKER_OPEN_SOURCE;
import static com.innodaredevil.dbbridge.engine.connector.nosqlprofile.NoSqlModelProfile.TestAccess.VENDOR_COMMERCIAL_ENV;

import com.innodaredevil.dbbridge.engine.connector.ConnectorFamily;
import com.innodaredevil.dbbridge.engine.connector.nosqlprofile.NoSqlModelProfile.TestAccess;
import java.util.List;

/**
 * NoSQL Phases 6–7 profiles: time-series/specialized and multi-model/emerging databases.
 */
final class NoSqlPhase6And7Profiles {
    private static final String PHASE_TS = "NOSQL-P6";
    private static final String PHASE_MULTI = "NOSQL-P7";
    private static final List<String> TS_POLICIES = List.of("timestamp_precision_and_retention_policy");

    private NoSqlPhase6And7Profiles() {}

    static List<NoSqlModelProfile> entries() {
        return List.of(
            // Phase 6 — Time-series & specialized
            ts("influxdb", "InfluxDB", DOCKER_OPEN_SOURCE, "influx-line-flux-sql", true, true,
                "Profile API/version families (v2 Flux vs v3 SQL) independently",
                "MIT", List.of("Bucket retention and nanosecond precision must be preserved")),
            ts("questdb-ts", "QuestDB (Native Time-Series)", DOCKER_OPEN_SOURCE, "ilp-native", true, true,
                "Distinguish ILP ingestion from QuestDB SQL read profile",
                "Apache-2.0", List.of("Designated timestamp partitioning required")),
            ts("tdengine", "TDengine", DOCKER_OPEN_SOURCE, "taos-native", true, true,
                "Supertable/subtable tags model series identity",
                "AGPL-3.0 / Commercial", List.of("Retention/keep policy per database")),
            ts("iotdb", "Apache IoTDB", DOCKER_OPEN_SOURCE, "iotdb-session", true, true,
                "Device/measurement tree path encodes series identity",
                "Apache-2.0", List.of("Timestamp precision configured per instance")),
            ts("victoria-metrics", "VictoriaMetrics", DOCKER_OPEN_SOURCE, "promql-http", true, true,
                "Time-series store with retention/label policies; bounded time-window reads",
                "Apache-2.0", List.of("Not a general mutable CRUD database")),
            new NoSqlModelProfile(
                "prometheus", "Prometheus", PHASE_TS, TIME_SERIES, DOCKER_OPEN_SOURCE, "remote-write-only",
                true, false, true, false, false, false,
                "Remote-write/export scope only; do not claim general CRUD or arbitrary read migration",
                "Apache-2.0",
                List.of("Remote-write-only target surface", "No general CRUD or schema DDL"),
                TS_POLICIES),
            ts("m3db", "M3DB", DOCKER_OPEN_SOURCE, "m3-http-grpc", true, true,
                "Namespace retention and block size define time-window boundaries",
                "Apache-2.0", List.of("Downsampling/aggregation namespaces differ")),
            ts("opentsdb", "OpenTSDB", DOCKER_OPEN_SOURCE, "opentsdb-http", true, true,
                "Tag cardinality and second/millisecond timestamps govern storage",
                "LGPL-2.1", List.of("Time-window pagination required")),
            ts("dolphindb", "DolphinDB", VENDOR_COMMERCIAL_ENV, "dolphindb-native", true, true,
                "Commercial distributed time-series/analytics engine",
                "Commercial", List.of("DFS partition schema required")),
            ts("greptimedb", "GreptimeDB", DOCKER_OPEN_SOURCE, "greptime-grpc-http", true, true,
                "Table/tag/field/timestamp model with multiple ingestion protocols",
                "Apache-2.0", List.of("Distinguish PromQL/Influx line protocol from SQL API")),

            // Phase 7 — Multi-model & emerging
            multi("surrealdb", "SurrealDB", DOCKER_OPEN_SOURCE, DOCUMENT, "surrealql-multi",
                "Multi-model profile; graph RELATE profile is tracked separately",
                "BSL-1.1", List.of("Namespace/database/record-id scoping required")),
            multi("fauna", "Fauna", CLOUD_EMULATOR_OR_ACCOUNT, DOCUMENT, "fql-v10-http",
                "Serverless transactional document model with FQL v10",
                "Commercial", List.of("Verify cloud lifecycle and regional endpoints")),
            multi("ferretdb", "FerretDB", DOCKER_OPEN_SOURCE, DOCUMENT, "mongodb-wire-postgres",
                "MongoDB wire protocol over PostgreSQL; test independently from MongoDB",
                "Apache-2.0", List.of("Unsupported MongoDB operators must fail explicitly")),
            multi("orientdb", "OrientDB", DOCKER_OPEN_SOURCE, DOCUMENT, "orient-document",
                "Document/multi-model profile distinct from OrientDB graph profile",
                "Apache-2.0", List.of("Record IDs change on target import")),
            multi("arangodb-multi", "ArangoDB (Multi-Model)", DOCKER_OPEN_SOURCE, DOCUMENT, "arango-multi",
                "Combined multi-model coordination profile; do not deduplicate away doc/graph profiles",
                "Apache-2.0", List.of("Transactions span explicit collection lists")),
            multi("foundationdb", "FoundationDB", DOCKER_OPEN_SOURCE, KEY_VALUE, "fdb-record-layer",
                "Requires an explicit tuple/record layer; raw KV has no native schema",
                "Apache-2.0", List.of("5-second transaction limit requires bounded batches")),
            multi("ignite", "Apache Ignite", DOCKER_OPEN_SOURCE, KEY_VALUE, "ignite-thin-client",
                "Separate KV cache, SQL, and compute API capabilities",
                "Apache-2.0", List.of("Distinguish Ignite 2.x vs 3.x APIs")),
            multi("cratedb", "CrateDB", DOCKER_OPEN_SOURCE, DOCUMENT, "crate-pg-wire-doc",
                "Distributed SQL/document engine; object/array semantics differ from PostgreSQL",
                "Apache-2.0", List.of("Eventual consistency on refresh")),
            multi("xtdb", "XTDB", DOCKER_OPEN_SOURCE, DOCUMENT, "xtdb-bitemporal",
                "Bi-temporal (valid-time / system-time) semantics must not be flattened silently",
                "MIT", List.of("Temporal history requires explicit export policy")),
            multi("terminusdb", "TerminusDB", DOCKER_OPEN_SOURCE, DOCUMENT, "terminus-woql-http",
                "Versioned document/graph store with branch/commit history",
                "Apache-2.0", List.of("Select explicit branch/commit snapshot"))
        );
    }

    private static NoSqlModelProfile ts(
        String id, String name, TestAccess access, String api,
        boolean ttl, boolean cursor, String caveat, String license, List<String> limits
    ) {
        return new NoSqlModelProfile(
            id, name, PHASE_TS, TIME_SERIES, access, api,
            ttl, cursor, true, false, false, false,
            caveat, license, limits, TS_POLICIES);
    }

    private static NoSqlModelProfile multi(
        String id, String name, TestAccess access, ConnectorFamily family, String api,
        String caveat, String license, List<String> limits
    ) {
        return new NoSqlModelProfile(
            id, name, PHASE_MULTI, family, access, api,
            false, true, true, false, false, false,
            caveat, license, limits,
            List.of("multimodel_profile_selection"));
    }
}
