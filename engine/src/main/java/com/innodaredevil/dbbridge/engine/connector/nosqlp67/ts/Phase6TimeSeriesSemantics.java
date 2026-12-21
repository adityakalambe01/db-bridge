package com.innodaredevil.dbbridge.engine.connector.nosqlp67.ts;

import java.util.List;
import java.util.Optional;

/**
 * Provider-specific native semantics for NoSQL Phase 6 time-series databases.
 */
public final class Phase6TimeSeriesSemantics {
    private static final List<TimeSeriesProviderSemantics> ALL = List.of(
        new TimeSeriesProviderSemantics("influxdb", "InfluxDB",
            "measurement + tag set + field key (v2 Flux vs v3 SQL distinct)", "nanosecond (ns)",
            "Bucket retention duration + downsampling tasks", "Time-window range query + limit",
            false, false, 5000,
            "com.influxdb:influxdb-client-java", "7.x", "MIT",
            "Docker image influxdb:2.7 (v3 profiled separately)"),
        new TimeSeriesProviderSemantics("questdb-ts", "QuestDB (Native Time-Series)",
            "table + symbol tags + designated timestamp (distinct from SQL profile)", "nanosecond (ns)",
            "Time-based partition TTL / drop", "Time-window ILP write / SQL range read",
            false, false, 5000,
            "org.questdb:questdb (ILP client)", "8.x", "Apache-2.0",
            "Docker image questdb/questdb"),
        new TimeSeriesProviderSemantics("tdengine", "TDengine",
            "supertable + subtable tags", "millisecond/microsecond/nanosecond",
            "Database keep/retention days", "Time-window SELECT + limit/offset",
            false, false, 5000,
            "com.taosdata.jdbc:taos-jdbcdriver", "3.x", "AGPL-3.0 / Commercial",
            "Docker image tdengine/tdengine"),
        new TimeSeriesProviderSemantics("iotdb", "Apache IoTDB",
            "device path + measurement tree", "millisecond/microsecond/nanosecond",
            "TTL per storage group/database", "Time-range query with fetchSize",
            false, false, 5000,
            "org.apache.iotdb:iotdb-session", "1.3.x", "Apache-2.0",
            "Docker image apache/iotdb"),
        new TimeSeriesProviderSemantics("victoria-metrics", "VictoriaMetrics",
            "metric name + sorted label set", "millisecond (ms)",
            "Global/tenant retentionPeriod", "Bounded PromQL /api/v1/export time range",
            false, false, 5000,
            "HTTP PromQL / export client", "1.x", "Apache-2.0",
            "Docker image victoriametrics/victoria-metrics"),
        new TimeSeriesProviderSemantics("prometheus", "Prometheus",
            "metric name + sorted label set", "millisecond (ms)",
            "TSDB retention time/size", "Remote-write-only (no general CRUD migration read)",
            true, false, 1000,
            "Protobuf remote-write HTTP", "2.x/3.x", "Apache-2.0",
            "Docker image prom/prometheus"),
        new TimeSeriesProviderSemantics("m3db", "M3DB",
            "namespace + ID + sorted tags", "nanosecond (ns)",
            "Namespace retention & block size", "Time-window fetch by tag query",
            false, false, 5000,
            "HTTP / gRPC client", "1.x", "Apache-2.0",
            "Docker image quay.io/m3db/m3dbnode"),
        new TimeSeriesProviderSemantics("opentsdb", "OpenTSDB",
            "metric + tagk/tagv map", "second / millisecond",
            "HBase TTL / compaction policy", "Start/end time-window scan",
            false, false, 2000,
            "OpenTSDB HTTP API", "2.4.x", "LGPL-2.1",
            "Docker image petergrace/opentsdb-docker"),
        new TimeSeriesProviderSemantics("dolphindb", "DolphinDB",
            "DFS partitioned table + symbol columns", "nanosecond (ns)",
            "Partition retention scripts", "Time-partitioned cursor query",
            false, false, 5000,
            "com.dolphindb:dolphindb-javaapi", "2.x/3.x", "Commercial",
            "Manual DolphinDB vendor environment"),
        new TimeSeriesProviderSemantics("greptimedb", "GreptimeDB",
            "table + tag columns + field columns + ts", "nanosecond (ns)",
            "Table TTL option", "Time-range query with limit",
            false, false, 5000,
            "io.greptime:greptimedb-ingest", "0.9.x+", "Apache-2.0",
            "Docker image greptime/greptimedb")
    );

    private Phase6TimeSeriesSemantics() {}

    public static List<TimeSeriesProviderSemantics> all() {
        return ALL;
    }

    public static Optional<TimeSeriesProviderSemantics> findById(String profileId) {
        if (profileId == null || profileId.isBlank()) {
            return Optional.empty();
        }
        return ALL.stream().filter(p -> p.profileId().equalsIgnoreCase(profileId)).findFirst();
    }
}
