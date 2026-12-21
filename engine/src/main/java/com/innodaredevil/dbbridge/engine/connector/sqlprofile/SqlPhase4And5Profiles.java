package com.innodaredevil.dbbridge.engine.connector.sqlprofile;

import static com.innodaredevil.dbbridge.engine.connector.ConnectorFamily.SQL;
import static com.innodaredevil.dbbridge.engine.connector.ConnectorFamily.TIME_SERIES;
import static com.innodaredevil.dbbridge.engine.connector.sqlprofile.SqlDialectProfile.PaginationStyle.LIMIT_OFFSET;
import static com.innodaredevil.dbbridge.engine.connector.sqlprofile.SqlDialectProfile.PaginationStyle.NONE_OR_API_SPECIFIC;
import static com.innodaredevil.dbbridge.engine.connector.sqlprofile.SqlDialectProfile.PaginationStyle.OFFSET_FETCH;
import static com.innodaredevil.dbbridge.engine.connector.sqlprofile.SqlDialectProfile.PaginationStyle.TIME_RANGE_PARTITION;
import static com.innodaredevil.dbbridge.engine.connector.sqlprofile.SqlDialectProfile.TestAccess.CLOUD_EMULATOR_OR_ACCOUNT;
import static com.innodaredevil.dbbridge.engine.connector.sqlprofile.SqlDialectProfile.TestAccess.DOCKER_OPEN_SOURCE;
import static com.innodaredevil.dbbridge.engine.connector.sqlprofile.SqlDialectProfile.TestAccess.VENDOR_COMMERCIAL_ENV;

import java.util.List;

/**
 * SQL Phase 4 (advanced/specialized) and Phase 5 (legacy/specialized) profiles.
 */
final class SqlPhase4And5Profiles {
    private SqlPhase4And5Profiles() {}

    static List<SqlDialectProfile> profiles() {
        return List.of(
            // SQL Phase 4
            new SqlDialectProfile("informix", "Informix", "SQL-P4", SQL, VENDOR_COMMERCIAL_ENV,
                "\"", OFFSET_FETCH, false, true, false, false, false, false,
                "Legacy enterprise DB requiring IBM driver/license", "IBM License",
                List.of("Vendor environment required")),
            new SqlDialectProfile("teradata", "Teradata", "SQL-P4", SQL, VENDOR_COMMERCIAL_ENV,
                "\"", OFFSET_FETCH, false, false, true, false, false, false,
                "Enterprise warehouse requiring terajdbc and workload controls", "Commercial",
                List.of("Vendor environment required")),
            new SqlDialectProfile("nuodb", "NuoDB", "SQL-P4", SQL, VENDOR_COMMERCIAL_ENV,
                "\"", OFFSET_FETCH, false, true, false, false, false, false,
                "Distributed SQL requiring commercial driver/access", "Commercial",
                List.of("Testability blocked without vendor access")),
            new SqlDialectProfile("voltdb", "VoltDB", "SQL-P4", SQL, VENDOR_COMMERCIAL_ENV,
                "\"", OFFSET_FETCH, false, true, false, false, false, false,
                "Partitioned in-memory stored-procedure engine", "Commercial/GPL",
                List.of("Do not infer general JDBC writes")),
            new SqlDialectProfile("spanner", "Google Spanner", "SQL-P4", SQL, CLOUD_EMULATOR_OR_ACCOUNT,
                "`", LIMIT_OFFSET, false, true, false, false, false, true,
                "Globally distributed SQL with commit-timestamp and dialect editions", "Apache-2.0",
                List.of("GCP emulator or account required")),
            new SqlDialectProfile("vitess", "Vitess", "SQL-P4", SQL, DOCKER_OPEN_SOURCE,
                "`", LIMIT_OFFSET, false, true, false, false, false, false,
                "Sharded MySQL proxy requiring vschema topology awareness", "Apache-2.0",
                List.of("Cross-shard DDL/transactions restricted")),
            new SqlDialectProfile("pinot", "Apache Pinot", "SQL-P4", SQL, DOCKER_OPEN_SOURCE,
                "\"", LIMIT_OFFSET, false, false, false, false, false, false,
                "Realtime OLAP; read-oriented query profile separate from ingestion", "Apache-2.0",
                List.of("Read-only SQL surface; ingestion uses separate API")),
            new SqlDialectProfile("druid", "Apache Druid", "SQL-P4", SQL, DOCKER_OPEN_SOURCE,
                "\"", LIMIT_OFFSET, false, false, false, false, false, false,
                "Realtime OLAP; ingestion task API differs from SQL INSERT", "Apache-2.0",
                List.of("Read-only SQL surface; segment ingestion required")),
            new SqlDialectProfile("monetdb", "MonetDB", "SQL-P4", SQL, DOCKER_OPEN_SOURCE,
                "\"", LIMIT_OFFSET, false, true, false, false, false, false,
                "Columnar SQL candidate requiring dedicated type catalog", "MPL-2.0",
                List.of("Awaiting provider contract suite")),
            new SqlDialectProfile("exasol", "Exasol", "SQL-P4", SQL, VENDOR_COMMERCIAL_ENV,
                "\"", LIMIT_OFFSET, false, false, true, false, false, false,
                "In-memory MPP warehouse requiring vendor container", "MIT",
                List.of("Vendor container required")),
            new SqlDialectProfile("timescaledb", "TimescaleDB", "SQL-P4", TIME_SERIES, DOCKER_OPEN_SOURCE,
                "\"", TIME_RANGE_PARTITION, false, true, false, false, false, false,
                "PostgreSQL extension for hypertables; do not duplicate PostgreSQL provider", "Apache-2.0/TSL",
                List.of("Hypertable/retention metadata required")),
            new SqlDialectProfile("questdb", "QuestDB", "SQL-P4", TIME_SERIES, DOCKER_OPEN_SOURCE,
                "\"", TIME_RANGE_PARTITION, false, false, true, false, false, false,
                "Time-series pgwire/ILP engine; separate SQL from native ILP ingestion", "Apache-2.0",
                List.of("Designated timestamp and retention semantics")),
            new SqlDialectProfile("influxdb", "InfluxDB", "SQL-P4", TIME_SERIES, DOCKER_OPEN_SOURCE,
                "\"", TIME_RANGE_PARTITION, false, false, true, false, false, false,
                "Time-series Flight SQL/HTTP engine with measurement model", "MIT",
                List.of("Separate SQL endpoint from native write API")),
            new SqlDialectProfile("iotdb", "Apache IoTDB", "SQL-P4", TIME_SERIES, DOCKER_OPEN_SOURCE,
                "`", TIME_RANGE_PARTITION, false, false, true, false, false, false,
                "Industrial time-series tree/table model", "Apache-2.0",
                List.of("Timestamp precision and partition rules differ")),
            new SqlDialectProfile("tdengine", "TDengine", "SQL-P4", TIME_SERIES, DOCKER_OPEN_SOURCE,
                "`", TIME_RANGE_PARTITION, false, false, true, false, false, false,
                "Super-table time-series model requiring AGPL license review", "AGPL-3.0",
                List.of("License review required before bundling driver")),
            // SQL Phase 5
            new SqlDialectProfile("opentsdb", "OpenTSDB", "SQL-P5", TIME_SERIES, DOCKER_OPEN_SOURCE,
                "\"", NONE_OR_API_SPECIFIC, false, false, false, false, false, false,
                "Legacy HTTP time-series API, not general SQL", "LGPL-2.1",
                List.of("Export API scope only")),
            new SqlDialectProfile("ingres", "Ingres", "SQL-P5", SQL, VENDOR_COMMERCIAL_ENV,
                "\"", OFFSET_FETCH, false, true, false, false, false, false,
                "Legacy commercial RDBMS", "Commercial", List.of("Vendor access required")),
            new SqlDialectProfile("maxdb", "SAP MaxDB", "SQL-P5", SQL, VENDOR_COMMERCIAL_ENV,
                "\"", OFFSET_FETCH, false, true, false, false, false, false,
                "Legacy SAP RDBMS", "SAP License", List.of("Vendor license/access required")),
            new SqlDialectProfile("actian-vector", "Actian Vector", "SQL-P5", SQL, VENDOR_COMMERCIAL_ENV,
                "\"", OFFSET_FETCH, false, false, false, false, false, false,
                "Commercial vectorized analytical DB", "Commercial", List.of("Vendor access required")),
            new SqlDialectProfile("raima", "Raima Database Manager", "SQL-P5", SQL, VENDOR_COMMERCIAL_ENV,
                "\"", OFFSET_FETCH, false, true, false, false, true, false,
                "Embedded commercial RDBMS", "Commercial", List.of("Vendor SDK required")),
            new SqlDialectProfile("actian-zen", "Actian Zen", "SQL-P5", SQL, VENDOR_COMMERCIAL_ENV,
                "\"", OFFSET_FETCH, false, true, false, false, true, false,
                "Embedded commercial database", "Commercial", List.of("Vendor access required")),
            new SqlDialectProfile("interbase", "InterBase", "SQL-P5", SQL, VENDOR_COMMERCIAL_ENV,
                "\"", OFFSET_FETCH, false, true, false, false, false, false,
                "Commercial RDBMS related to Firebird", "Commercial", List.of("Vendor access required")),
            new SqlDialectProfile("mimer", "Mimer SQL", "SQL-P5", SQL, VENDOR_COMMERCIAL_ENV,
                "\"", OFFSET_FETCH, false, true, false, false, false, false,
                "Commercial standards-focused RDBMS", "Commercial", List.of("Vendor access required")),
            new SqlDialectProfile("virtuoso", "Virtuoso", "SQL-P5", SQL, DOCKER_OPEN_SOURCE,
                "\"", OFFSET_FETCH, false, true, false, false, false, false,
                "Multi-model SQL/RDF/graph engine; separate profiles per API", "GPL/Commercial",
                List.of("RDF/graph APIs are distinct from SQL")),
            new SqlDialectProfile("ignite", "Apache Ignite", "SQL-P5", SQL, DOCKER_OPEN_SOURCE,
                "\"", LIMIT_OFFSET, false, false, false, false, false, false,
                "Distributed in-memory SQL/KV grid; separate cache API from SQL", "Apache-2.0",
                List.of("Persistence mode must be explicit")),
            new SqlDialectProfile("foundationdb", "FoundationDB", "SQL-P5", SQL, DOCKER_OPEN_SOURCE,
                "\"", NONE_OR_API_SPECIFIC, false, true, false, false, false, true,
                "Ordered KV foundation; raw KV is not SQL support without a record layer", "Apache-2.0",
                List.of("Select explicit record layer before enabling SQL profile"))
        );
    }
}
