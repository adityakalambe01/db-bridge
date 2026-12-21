package com.innodaredevil.dbbridge.engine.connector.nosqlp345.wide;

import java.util.List;
import java.util.Optional;

/**
 * Provider-specific native semantics for NoSQL Phase 4 wide-column stores.
 */
public final class Phase4WideColumnSemantics {
    private static final List<WideColumnProviderSemantics> ALL = List.of(
        new WideColumnProviderSemantics("hbase", "Apache HBase",
            "Row key + column family + qualifier", "Cell millisecond timestamps",
            "Column-family TTL in seconds", "Strong per-row", "Scan with start/stop row + caching",
            false, false, 1000,
            "org.apache.hbase:hbase-client", "2.5.x", "Apache-2.0",
            "Docker image harisekhon/hbase"),
        new WideColumnProviderSemantics("bigtable", "Google Bigtable",
            "Row key + column family + qualifier", "Cell microsecond timestamps + GC rules",
            "MaxAge / MaxVersions GC policies", "Strong single-cluster; eventual replicated",
            "ReadRows with RowSet range + rowsLimit", false, false, 1000,
            "com.google.cloud:google-cloud-bigtable", "2.x", "Apache-2.0",
            "Bigtable Emulator (gcloud/Docker) or GCP project"),
        new WideColumnProviderSemantics("accumulo", "Apache Accumulo",
            "Row + family + qualifier + visibility", "Cell timestamp + visibility expression",
            "Iterator-based age-off policy", "Strong per-tablet", "Scanner with Range + batch size",
            false, false, 1000,
            "org.apache.accumulo:accumulo-core", "2.1.x", "Apache-2.0",
            "Docker Uno/Accumulo cluster"),
        new WideColumnProviderSemantics("scylladb-wide", "ScyllaDB (Wide-Column)",
            "Partition key + clustering columns", "Write timestamps (microseconds)",
            "Per-table / per-cell TTL seconds", "Tunable CQL consistency levels",
            "PagingState token + fetchSize", false, false, 1000,
            "com.scylladb:java-driver-core", "4.x", "Apache-2.0",
            "Docker image scylladb/scylla (CQL port 9042)"),
        new WideColumnProviderSemantics("kudu", "Apache Kudu",
            "Typed primary key (hash/range partitions)", "Snapshot read timestamp",
            "No native per-cell TTL", "Read-at-snapshot / linearizable leader",
            "KuduScanner with predicates + batchSizeBytes", false, false, 2000,
            "org.apache.kudu:kudu-client", "1.17.x", "Apache-2.0",
            "Docker image apache/kudu"),
        new WideColumnProviderSemantics("apache-ozone", "Apache Ozone",
            "Volume / bucket / object key (NOT wide-column table)", "Object versioning",
            "Bucket lifecycle rules", "Raft/OM consistent metadata",
            "Object listing continuation token", false, true, 1000,
            "org.apache.hadoop:hadoop-ozone-client", "1.4.x", "Apache-2.0",
            "Evaluation only — not implemented as a database connector")
    );

    private Phase4WideColumnSemantics() {}

    public static List<WideColumnProviderSemantics> all() {
        return ALL;
    }

    public static Optional<WideColumnProviderSemantics> findById(String profileId) {
        if (profileId == null || profileId.isBlank()) {
            return Optional.empty();
        }
        return ALL.stream().filter(p -> p.profileId().equalsIgnoreCase(profileId)).findFirst();
    }
}
