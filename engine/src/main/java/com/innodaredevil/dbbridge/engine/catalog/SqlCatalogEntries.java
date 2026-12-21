package com.innodaredevil.dbbridge.engine.catalog;

import static com.innodaredevil.dbbridge.engine.catalog.CatalogEntry.SupportStatus.CANDIDATE_PLANNED;
import static com.innodaredevil.dbbridge.engine.catalog.CatalogEntry.SupportStatus.IMPLEMENTED_CORE;
import static com.innodaredevil.dbbridge.engine.catalog.CatalogEntry.SupportStatus.PROVIDER_SCAFFOLD;
import static com.innodaredevil.dbbridge.engine.catalog.CatalogEntry.SupportStatus.REQUIRES_VENDOR_ENV;
import static com.innodaredevil.dbbridge.engine.catalog.CatalogEntry.Track.SQL;
import static com.innodaredevil.dbbridge.engine.connector.ConnectorFamily.TIME_SERIES;

import com.innodaredevil.dbbridge.engine.connector.ConnectorFamily;
import java.util.List;

/**
 * SQL connector coverage catalog covering Phases 1–5 and retained candidates.
 * Generic JDBC connectivity alone never qualifies a product as supported.
 */
final class SqlCatalogEntries {
    private SqlCatalogEntries() {}

    static List<CatalogEntry> entries() {
        return List.of(
            // SQL Phase 1 — Core
            sql("postgresql", "PostgreSQL", "SQL-P1", IMPLEMENTED_CORE, "pgJDBC", "BSD-2-Clause",
                "Core provider implemented with streaming, DDL, and contract suite"),
            sql("mysql", "MySQL", "SQL-P1", IMPLEMENTED_CORE, "mysql-connector-j", "GPL-2.0/Universal",
                "Core provider implemented with streaming, metadata, and contract suite"),
            sql("mariadb", "MariaDB", "SQL-P1", IMPLEMENTED_CORE, "mariadb-java-client", "LGPL-2.1",
                "Core provider implemented with MariaDB dialect and contract suite"),
            sql("sqlserver", "Microsoft SQL Server", "SQL-P1", IMPLEMENTED_CORE, "mssql-jdbc", "MIT",
                "Core provider implemented with T-SQL quoting and contract suite"),
            sql("sqlite", "SQLite", "SQL-P1", IMPLEMENTED_CORE, "sqlite-jdbc", "Apache-2.0",
                "Core embedded provider verified with end-to-end migration tests"),
            // SQL Phase 2 — Enterprise & Distributed
            sql("oracle", "Oracle Database", "SQL-P2", REQUIRES_VENDOR_ENV, "ojdbc", "Oracle Free Use",
                "Requires vendor container/license acceptance and dedicated dialect profile"),
            sql("db2", "IBM Db2", "SQL-P2", REQUIRES_VENDOR_ENV, "jcc", "IBM License",
                "Enterprise driver requires vendor runtime validation"),
            sql("sap-hana", "SAP HANA", "SQL-P2", REQUIRES_VENDOR_ENV, "ngdbc", "SAP License",
                "Requires SAP HANA Express or licensed environment"),
            sql("sap-ase", "SAP ASE", "SQL-P2", REQUIRES_VENDOR_ENV, "jConnect", "SAP License",
                "Legacy enterprise dialect requires separate metadata verification"),
            sql("firebird", "Firebird", "SQL-P2", PROVIDER_SCAFFOLD, "Jaybird", "LGPL-2.1",
                "Provider scaffold registered; requires Jaybird driver and Firebird container tests"),
            sql("cockroachdb", "CockroachDB", "SQL-P2", PROVIDER_SCAFFOLD, "pgJDBC wire", "BSL/Apache-2.0",
                "Provider scaffold registered with 40001 retry profile; requires CockroachDB cluster tests"),
            sql("tidb", "TiDB", "SQL-P2", PROVIDER_SCAFFOLD, "mysql-connector-j wire", "Apache-2.0",
                "Provider scaffold registered with TiDB txn retry codes; requires TiDB cluster tests"),
            sql("yugabytedb", "YugabyteDB", "SQL-P2", PROVIDER_SCAFFOLD, "pgJDBC smart driver", "Apache-2.0",
                "YSQL provider scaffold registered (YCQL separated); requires YugabyteDB cluster tests"),
            sql("oceanbase", "OceanBase", "SQL-P2", PROVIDER_SCAFFOLD, "OceanBase JDBC", "MulanPSL-2.0",
                "Provider scaffold enforces explicit mysql/oracle mode; requires OceanBase tests"),
            // SQL Phase 3 — Embedded, Analytical & Cloud
            sql("h2", "H2 Database", "SQL-P3", IMPLEMENTED_CORE, "h2 JDBC", "MPL-2.0/EPL-1.0",
                "Embedded SQL provider verified in mem/file modes with bounded reads/writes and path policy"),
            sql("hsqldb", "HSQLDB", "SQL-P3", PROVIDER_SCAFFOLD, "hsqldb JDBC", "BSD-3-Clause",
                "Embedded SPI scaffold with mem/file/server modes and path policy; awaits driver & live tests"),
            sql("derby", "Apache Derby", "SQL-P3", PROVIDER_SCAFFOLD, "derby JDBC", "Apache-2.0",
                "Embedded SPI scaffold with embedded/network modes and path policy; awaits driver & live tests"),
            sql("duckdb", "DuckDB", "SQL-P3", PROVIDER_SCAFFOLD, "duckdb-jdbc", "MIT",
                "Embedded OLAP SPI scaffold with mem/file modes and path policy; awaits driver & live tests"),
            sql("clickhouse", "ClickHouse", "SQL-P3", CANDIDATE_PLANNED, "clickhouse-jdbc", "Apache-2.0",
                "Analytical column store; MergeTree DDL differs from OLTP"),
            sql("snowflake", "Snowflake", "SQL-P3", REQUIRES_VENDOR_ENV, "snowflake-jdbc", "Apache-2.0",
                "Cloud warehouse requires staged bulk loading and cloud credentials"),
            sql("bigquery", "Google BigQuery", "SQL-P3", REQUIRES_VENDOR_ENV, "BigQuery API/JDBC", "Apache-2.0",
                "Cloud warehouse requires GCP auth and billing-aware limits"),
            sql("redshift", "Amazon Redshift", "SQL-P3", REQUIRES_VENDOR_ENV, "redshift-jdbc", "Apache-2.0",
                "Cloud warehouse requires S3/COPY staging profile"),
            sql("synapse", "Azure Synapse Analytics", "SQL-P3", REQUIRES_VENDOR_ENV, "mssql-jdbc", "MIT",
                "Cloud warehouse requires PolyBase/COPY staging profile"),
            sql("vertica", "Vertica", "SQL-P3", REQUIRES_VENDOR_ENV, "vertica-jdbc", "Commercial",
                "Analytical DB requiring vendor test environment"),
            sql("greenplum", "Greenplum", "SQL-P3", CANDIDATE_PLANNED, "pgJDBC", "Apache-2.0",
                "Distributed PostgreSQL fork needing distribution-key profile"),
            sql("doris", "Apache Doris", "SQL-P3", CANDIDATE_PLANNED, "mysql-connector-j wire", "Apache-2.0",
                "MPP analytical DB requiring stream-load profile"),
            sql("starrocks", "StarRocks", "SQL-P3", CANDIDATE_PLANNED, "mysql-connector-j wire", "Apache-2.0",
                "MPP analytical DB requiring stream-load profile"),
            sql("singlestore", "SingleStore", "SQL-P3", REQUIRES_VENDOR_ENV, "singlestore-jdbc", "LGPL-2.1",
                "Distributed SQL needing shard-key metadata profile"),
            // SQL Phase 4 — Advanced & Specialized
            sql("informix", "Informix", "SQL-P4", REQUIRES_VENDOR_ENV, "ifxjdbc", "IBM License",
                "Specialized/legacy enterprise system"),
            sql("teradata", "Teradata", "SQL-P4", REQUIRES_VENDOR_ENV, "terajdbc", "Commercial",
                "Enterprise warehouse requiring vendor environment"),
            sql("nuodb", "NuoDB", "SQL-P4", REQUIRES_VENDOR_ENV, "nuodb-jdbc", "Commercial",
                "Distributed SQL requiring vendor environment"),
            sql("voltdb", "VoltDB", "SQL-P4", REQUIRES_VENDOR_ENV, "voltdbclient", "Commercial/GPL",
                "In-memory transactional SQL with stored-proc model"),
            sql("spanner", "Google Spanner", "SQL-P4", REQUIRES_VENDOR_ENV, "spanner-jdbc", "Apache-2.0",
                "Cloud globally distributed SQL requiring GCP emulator/account"),
            sql("vitess", "Vitess", "SQL-P4", CANDIDATE_PLANNED, "mysql-connector-j wire", "Apache-2.0",
                "Sharded MySQL needing vschema awareness"),
            sql("pinot", "Apache Pinot", "SQL-P4", CANDIDATE_PLANNED, "pinot-jdbc", "Apache-2.0",
                "Realtime OLAP; read-oriented query profile"),
            sql("druid", "Apache Druid", "SQL-P4", CANDIDATE_PLANNED, "druid-avatica", "Apache-2.0",
                "Realtime OLAP; ingestion spec differs from SQL INSERT"),
            sql("monetdb", "MonetDB", "SQL-P4", CANDIDATE_PLANNED, "monetdb-jdbc", "MPL-2.0",
                "Columnar research/OLAP SQL candidate"),
            sql("exasol", "Exasol", "SQL-P4", REQUIRES_VENDOR_ENV, "exasol-jdbc", "MIT",
                "In-memory MPP warehouse requiring vendor container"),
            typed("timescaledb", "TimescaleDB", TIME_SERIES, "SQL-P4", CANDIDATE_PLANNED, "pgJDBC",
                "Apache-2.0/TSL", "Hypertable and retention metadata profile required"),
            typed("questdb", "QuestDB", TIME_SERIES, "SQL-P4", CANDIDATE_PLANNED, "pgwire/ILP",
                "Apache-2.0", "Time-series designated timestamp and ILP ingestion profile"),
            typed("influxdb", "InfluxDB", TIME_SERIES, "SQL-P4", CANDIDATE_PLANNED, "Flight SQL/HTTP",
                "MIT", "Time-series retention/measurement model profile"),
            typed("iotdb", "Apache IoTDB", TIME_SERIES, "SQL-P4", CANDIDATE_PLANNED, "iotdb-jdbc",
                "Apache-2.0", "Industrial time-series tree/table model"),
            typed("tdengine", "TDengine", TIME_SERIES, "SQL-P4", CANDIDATE_PLANNED, "taos-jdbcdriver",
                "AGPL-3.0", "Super-table time-series model requires license review"),
            // SQL Phase 5 — Legacy & Specialized
            sql("opentsdb", "OpenTSDB", "SQL-P5", CANDIDATE_PLANNED, "HTTP API", "LGPL-2.1",
                "Legacy time-series system"),
            sql("ingres", "Ingres", "SQL-P5", REQUIRES_VENDOR_ENV, "iijdbc", "Commercial",
                "Legacy RDBMS requiring vendor access"),
            sql("maxdb", "SAP MaxDB", "SQL-P5", REQUIRES_VENDOR_ENV, "sapdbc", "SAP License",
                "Legacy enterprise RDBMS"),
            sql("actian-vector", "Actian Vector", "SQL-P5", REQUIRES_VENDOR_ENV, "iijdbc", "Commercial",
                "Commercial vectorized analytical DB"),
            sql("raima", "Raima Database Manager", "SQL-P5", REQUIRES_VENDOR_ENV, "rdm-jdbc", "Commercial",
                "Embedded commercial RDBMS"),
            sql("actian-zen", "Actian Zen", "SQL-P5", REQUIRES_VENDOR_ENV, "zen-jdbc", "Commercial",
                "Embedded commercial database"),
            sql("interbase", "InterBase", "SQL-P5", REQUIRES_VENDOR_ENV, "interclient", "Commercial",
                "Commercial RDBMS related to Firebird"),
            sql("mimer", "Mimer SQL", "SQL-P5", REQUIRES_VENDOR_ENV, "mimer-jdbc", "Commercial",
                "Commercial standards-focused RDBMS"),
            sql("virtuoso", "Virtuoso", "SQL-P5", CANDIDATE_PLANNED, "virtjdbc", "GPL/Commercial",
                "Multi-model SQL/RDF engine"),
            sql("ignite", "Apache Ignite", "SQL-P5", CANDIDATE_PLANNED, "ignite-jdbc", "Apache-2.0",
                "Distributed in-memory SQL/KV grid"),
            sql("foundationdb", "FoundationDB", "SQL-P5", CANDIDATE_PLANNED, "fdb-java", "Apache-2.0",
                "Ordered KV foundation with separate layer semantics"),
            // Retained prior candidates
            sql("citus", "Citus", "SQL-EXTRA", CANDIDATE_PLANNED, "pgJDBC", "AGPL-3.0",
                "Distributed PostgreSQL extension requiring distribution-column profile"),
            sql("hive", "Apache Hive", "SQL-EXTRA", CANDIDATE_PLANNED, "hive-jdbc", "Apache-2.0",
                "Batch warehouse over HiveServer2"),
            sql("impala", "Apache Impala", "SQL-EXTRA", CANDIDATE_PLANNED, "impala-jdbc", "Apache-2.0",
                "Analytical query engine over HDFS/Iceberg"),
            sql("trino", "Trino", "SQL-EXTRA", CANDIDATE_PLANNED, "trino-jdbc", "Apache-2.0",
                "Federated SQL query engine; read-first profile"),
            sql("presto", "Presto", "SQL-EXTRA", CANDIDATE_PLANNED, "presto-jdbc", "Apache-2.0",
                "Federated SQL query engine; read-first profile"),
            sql("firebolt", "Firebolt", "SQL-EXTRA", REQUIRES_VENDOR_ENV, "firebolt-jdbc", "Apache-2.0",
                "Cloud warehouse requiring vendor account"),
            sql("motherduck", "MotherDuck", "SQL-EXTRA", REQUIRES_VENDOR_ENV, "duckdb-jdbc", "Commercial",
                "Cloud-hosted DuckDB requiring account token"),
            sql("openedge", "OpenEdge", "SQL-EXTRA", REQUIRES_VENDOR_ENV, "openedge-jdbc", "Commercial",
                "Commercial legacy application DB"),
            sql("percona", "Percona Server for MySQL", "SQL-EXTRA", CANDIDATE_PLANNED, "mysql-connector-j",
                "GPL-2.0", "MySQL-compatible server requiring independent verification")
        );
    }

    private static CatalogEntry sql(
        String id, String name, String phase, CatalogEntry.SupportStatus status,
        String driver, String license, String rationale
    ) {
        return new CatalogEntry(id, name, ConnectorFamily.SQL, SQL, phase, status, driver, license, rationale);
    }

    private static CatalogEntry typed(
        String id, String name, ConnectorFamily family, String phase,
        CatalogEntry.SupportStatus status, String driver, String license, String rationale
    ) {
        return new CatalogEntry(id, name, family, SQL, phase, status, driver, license, rationale);
    }
}
