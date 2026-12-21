package com.innodaredevil.dbbridge.engine.connector.sqladvanced;

import static com.innodaredevil.dbbridge.engine.connector.sqladvanced.SpecializedSqlProfile.ApiSurface.GENERAL_SQL;
import static com.innodaredevil.dbbridge.engine.connector.sqladvanced.SpecializedSqlProfile.ApiSurface.PG_EXTENSION;
import static com.innodaredevil.dbbridge.engine.connector.sqladvanced.SpecializedSqlProfile.ApiSurface.READ_ONLY_OLAP;
import static com.innodaredevil.dbbridge.engine.connector.sqladvanced.SpecializedSqlProfile.ApiSurface.SHARDED_PROXY;
import static com.innodaredevil.dbbridge.engine.connector.sqladvanced.SpecializedSqlProfile.ApiSurface.STORED_PROC_SQL;
import static com.innodaredevil.dbbridge.engine.connector.sqladvanced.SpecializedSqlProfile.ApiSurface.TIME_SERIES_DUAL_API;
import static com.innodaredevil.dbbridge.engine.connector.sqlprofile.SqlDialectProfile.TestAccess.CLOUD_EMULATOR_OR_ACCOUNT;
import static com.innodaredevil.dbbridge.engine.connector.sqlprofile.SqlDialectProfile.TestAccess.DOCKER_OPEN_SOURCE;
import static com.innodaredevil.dbbridge.engine.connector.sqlprofile.SqlDialectProfile.TestAccess.VENDOR_COMMERCIAL_ENV;

import com.innodaredevil.dbbridge.engine.connector.ConnectorCapabilities;
import java.util.List;
import java.util.Optional;

/**
 * Authoritative profiles for all 15 SQL Phase 4 advanced and specialized databases.
 */
public final class Phase4SpecializedProfiles {
    private static final ConnectorCapabilities READ_WRITE_NO_DDL =
        new ConnectorCapabilities(true, true, true, true, false, false, true, false, false, true);
    private static final ConnectorCapabilities READ_ONLY_QUERY =
        new ConnectorCapabilities(true, true, true, false, false, false, false, false, false, true);
    private static final ConnectorCapabilities TIME_SERIES_DUAL =
        new ConnectorCapabilities(true, true, true, true, false, false, false, true, false, true);

    private static final List<SpecializedSqlProfile> ALL = List.of(
        new SpecializedSqlProfile("informix", "Informix", GENERAL_SQL, VENDOR_COMMERCIAL_ENV,
            "ifxjdbc", "IBM License", true, false, READ_WRITE_NO_DDL,
            List.of("DDL generation", "Checkpointing"), "Requires IBM vendor environment"),
        new SpecializedSqlProfile("teradata", "Teradata", GENERAL_SQL, VENDOR_COMMERCIAL_ENV,
            "terajdbc", "Commercial", true, false, READ_WRITE_NO_DDL,
            List.of("DDL generation", "Unbounded scans"), "Workload controls and vendor access required"),
        new SpecializedSqlProfile("nuodb", "NuoDB", GENERAL_SQL, VENDOR_COMMERCIAL_ENV,
            "nuodb-jdbc", "Commercial", true, false, READ_WRITE_NO_DDL,
            List.of("DDL generation", "Checkpointing"), "Blocked on commercial driver/test access"),
        new SpecializedSqlProfile("voltdb", "VoltDB", STORED_PROC_SQL, VENDOR_COMMERCIAL_ENV,
            "voltdbclient", "Commercial/GPL", true, true, READ_ONLY_QUERY,
            List.of("General JDBC writes", "DDL generation"), "Partitioned stored-procedure model"),
        new SpecializedSqlProfile("spanner", "Google Spanner", GENERAL_SQL, CLOUD_EMULATOR_OR_ACCOUNT,
            "spanner-jdbc", "Apache-2.0", false, false, READ_WRITE_NO_DDL,
            List.of("DDL generation", "Checkpointing"), "Requires GCP emulator or account; commit timestamps"),
        new SpecializedSqlProfile("vitess", "Vitess", SHARDED_PROXY, DOCKER_OPEN_SOURCE,
            "mysql-connector-j wire", "Apache-2.0", false, false, READ_WRITE_NO_DDL,
            List.of("Cross-shard DDL", "Distributed XA txns"), "Requires vschema topology awareness"),
        new SpecializedSqlProfile("pinot", "Apache Pinot", READ_ONLY_OLAP, DOCKER_OPEN_SOURCE,
            "pinot-jdbc", "Apache-2.0", false, true, READ_ONLY_QUERY,
            List.of("SQL INSERT/UPDATE writes", "DDL generation"), "Read-only query surface; separate ingestion API"),
        new SpecializedSqlProfile("druid", "Apache Druid", READ_ONLY_OLAP, DOCKER_OPEN_SOURCE,
            "druid-avatica", "Apache-2.0", false, true, READ_ONLY_QUERY,
            List.of("SQL INSERT writes", "DDL generation"), "Read-only SQL; segment ingestion task API required"),
        new SpecializedSqlProfile("monetdb", "MonetDB", GENERAL_SQL, DOCKER_OPEN_SOURCE,
            "monetdb-jdbc", "MPL-2.0", false, false, READ_WRITE_NO_DDL,
            List.of("DDL generation", "Checkpointing"), "Columnar OLAP candidate awaiting live container tests"),
        new SpecializedSqlProfile("exasol", "Exasol", GENERAL_SQL, VENDOR_COMMERCIAL_ENV,
            "exasol-jdbc", "MIT", false, false, READ_WRITE_NO_DDL,
            List.of("DDL generation", "Checkpointing"), "Requires Exasol vendor container"),
        new SpecializedSqlProfile("timescaledb", "TimescaleDB", PG_EXTENSION, DOCKER_OPEN_SOURCE,
            "pgJDBC (extension profile)", "Apache-2.0/TSL", true, false, READ_WRITE_NO_DDL,
            List.of("Duplicate PG provider", "Auto hypertable DDL"), "PostgreSQL extension for hypertables/retention"),
        new SpecializedSqlProfile("questdb", "QuestDB", TIME_SERIES_DUAL_API, DOCKER_OPEN_SOURCE,
            "pgwire / ILP", "Apache-2.0", false, true, TIME_SERIES_DUAL,
            List.of("OLTP ACID txns", "DDL generation"), "Separate SQL endpoint from native ILP ingestion"),
        new SpecializedSqlProfile("influxdb", "InfluxDB", TIME_SERIES_DUAL_API, DOCKER_OPEN_SOURCE,
            "Flight SQL / HTTP", "MIT", false, true, TIME_SERIES_DUAL,
            List.of("OLTP ACID txns", "DDL generation"), "Separate SQL endpoint from native write API"),
        new SpecializedSqlProfile("iotdb", "Apache IoTDB", TIME_SERIES_DUAL_API, DOCKER_OPEN_SOURCE,
            "iotdb-jdbc", "Apache-2.0", false, true, TIME_SERIES_DUAL,
            List.of("OLTP ACID txns", "DDL generation"), "Industrial tree/table model; partition/precision rules"),
        new SpecializedSqlProfile("tdengine", "TDengine", TIME_SERIES_DUAL_API, DOCKER_OPEN_SOURCE,
            "taos-jdbcdriver", "AGPL-3.0", true, true, TIME_SERIES_DUAL,
            List.of("Bundling driver before AGPL review", "OLTP ACID txns"), "Super-table time-series model")
    );

    private Phase4SpecializedProfiles() {}

    public static List<SpecializedSqlProfile> all() {
        return ALL;
    }

    public static Optional<SpecializedSqlProfile> findById(String id) {
        if (id == null || id.isBlank()) return Optional.empty();
        return ALL.stream().filter(p -> p.id().equalsIgnoreCase(id)).findFirst();
    }
}
