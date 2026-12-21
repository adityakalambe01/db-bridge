package com.innodaredevil.dbbridge.engine.connector.analytical;

import com.innodaredevil.dbbridge.engine.connector.ConnectorCapabilities;
import java.util.List;
import java.util.Optional;

/**
 * Capability, staging, scan-limit, and licensing profiles for the 10 SQL
 * Phase 3 analytical and cloud warehouse providers. Never assumes external
 * cloud storage or OLTP transaction semantics.
 */
public final class AnalyticalWarehouseProfiles {
    public record WarehouseProfile(
        String id,
        String displayName,
        String driverOrProtocol,
        String licenseNote,
        boolean requiresOperatorStaging,
        boolean requiresScanCostLimit,
        int defaultMaxScanMb,
        String loadMechanism,
        ConnectorCapabilities capabilities
    ) {}

    private static final List<WarehouseProfile> ALL = List.of(
        new WarehouseProfile("clickhouse", "ClickHouse", "clickhouse-jdbc", "Apache-2.0",
            false, true, 1024, "Columnar batch insert / HTTP",
            new ConnectorCapabilities(true, true, true, true, false, false, false, true, false, true)),
        new WarehouseProfile("snowflake", "Snowflake", "snowflake-jdbc", "Apache-2.0",
            true, true, 2048, "PUT/COPY INTO via operator stage",
            new ConnectorCapabilities(true, true, true, true, false, false, false, true, false, true)),
        new WarehouseProfile("bigquery", "Google BigQuery", "BigQuery API/JDBC", "Apache-2.0",
            true, true, 1024, "GCS load job via operator stage",
            new ConnectorCapabilities(true, true, true, true, false, false, false, true, false, true)),
        new WarehouseProfile("redshift", "Amazon Redshift", "redshift-jdbc", "Apache-2.0",
            true, true, 2048, "S3 COPY via operator stage",
            new ConnectorCapabilities(true, true, true, true, false, false, true, true, false, true)),
        new WarehouseProfile("synapse", "Azure Synapse Analytics", "mssql-jdbc", "MIT",
            true, true, 2048, "PolyBase/COPY via operator Azure stage",
            new ConnectorCapabilities(true, true, true, true, false, false, false, true, false, true)),
        new WarehouseProfile("vertica", "Vertica", "vertica-jdbc", "Commercial",
            false, true, 2048, "COPY batch loader",
            new ConnectorCapabilities(true, true, true, true, false, false, false, true, false, true)),
        new WarehouseProfile("greenplum", "Greenplum", "pgJDBC", "Apache-2.0",
            false, true, 2048, "gpfdist / COPY distributed load",
            new ConnectorCapabilities(true, true, true, true, false, false, true, true, false, true)),
        new WarehouseProfile("doris", "Apache Doris", "mysql-connector-j wire", "Apache-2.0",
            false, true, 1024, "HTTP Stream Load",
            new ConnectorCapabilities(true, true, true, true, false, false, false, true, false, true)),
        new WarehouseProfile("starrocks", "StarRocks", "mysql-connector-j wire", "Apache-2.0",
            false, true, 1024, "HTTP Stream Load",
            new ConnectorCapabilities(true, true, true, true, false, false, false, true, false, true)),
        new WarehouseProfile("singlestore", "SingleStore", "singlestore-jdbc", "LGPL-2.1",
            false, true, 1024, "Distributed shard-aware batch load",
            new ConnectorCapabilities(true, true, true, true, false, false, true, true, false, true))
    );

    private AnalyticalWarehouseProfiles() {}

    public static List<WarehouseProfile> all() {
        return ALL;
    }

    public static Optional<WarehouseProfile> findById(String id) {
        if (id == null || id.isBlank()) return Optional.empty();
        return ALL.stream().filter(p -> p.id().equalsIgnoreCase(id)).findFirst();
    }
}
