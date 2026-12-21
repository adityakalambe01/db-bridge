package com.innodaredevil.dbbridge.engine.connector.sqlprofile;

import static com.innodaredevil.dbbridge.engine.connector.ConnectorFamily.SQL;
import static com.innodaredevil.dbbridge.engine.connector.sqlprofile.SqlDialectProfile.PaginationStyle.LIMIT_OFFSET;
import static com.innodaredevil.dbbridge.engine.connector.sqlprofile.SqlDialectProfile.PaginationStyle.OFFSET_FETCH;
import static com.innodaredevil.dbbridge.engine.connector.sqlprofile.SqlDialectProfile.TestAccess.CLOUD_EMULATOR_OR_ACCOUNT;
import static com.innodaredevil.dbbridge.engine.connector.sqlprofile.SqlDialectProfile.TestAccess.DOCKER_OPEN_SOURCE;
import static com.innodaredevil.dbbridge.engine.connector.sqlprofile.SqlDialectProfile.TestAccess.EMBEDDED_LOCAL;
import static com.innodaredevil.dbbridge.engine.connector.sqlprofile.SqlDialectProfile.TestAccess.VENDOR_COMMERCIAL_ENV;

import java.util.List;

/**
 * SQL Phase 3 dialect profiles: embedded SQL engines, analytical stores, and
 * cloud data warehouses.
 */
final class SqlPhase3Profiles {
    private SqlPhase3Profiles() {}

    static List<SqlDialectProfile> profiles() {
        return List.of(
            new SqlDialectProfile("h2", "H2 Database", "SQL-P3", SQL,
                EMBEDDED_LOCAL, "\"", OFFSET_FETCH, false, true, true, false, true, false,
                "Embedded Java SQL engine with mem and file modes; path policy restricts local file access",
                "MPL-2.0/EPL-1.0",
                List.of("File mode restricted by deployment path policy", "Not a multi-node server target")),
            new SqlDialectProfile("hsqldb", "HSQLDB", "SQL-P3", SQL,
                EMBEDDED_LOCAL, "\"", OFFSET_FETCH, false, true, false, false, true, false,
                "Embedded/server Java SQL engine requiring its own metadata and mode profile",
                "BSD-3-Clause",
                List.of("Candidate awaiting hsqldb JDBC driver and contract suite")),
            new SqlDialectProfile("derby", "Apache Derby", "SQL-P3", SQL,
                EMBEDDED_LOCAL, "\"", OFFSET_FETCH, false, true, false, false, true, false,
                "Embedded/network Java SQL engine with distinct lock and schema semantics",
                "Apache-2.0",
                List.of("Candidate awaiting derby JDBC driver and contract suite")),
            new SqlDialectProfile("duckdb", "DuckDB", "SQL-P3", SQL,
                EMBEDDED_LOCAL, "\"", LIMIT_OFFSET, false, true, false, false, true, false,
                "Embedded columnar OLAP engine with file/in-memory lifecycle",
                "MIT",
                List.of("Single-writer file lock semantics", "Awaiting duckdb-jdbc contract suite")),
            new SqlDialectProfile("clickhouse", "ClickHouse", "SQL-P3", SQL,
                DOCKER_OPEN_SOURCE, "`", LIMIT_OFFSET, false, false, true, false, false, false,
                "Analytical column store; MergeTree DDL and OLTP transactions do not match relational DBs",
                "Apache-2.0",
                List.of("No full ACID OLTP transactions", "Use columnar bulk-load profile")),
            new SqlDialectProfile("snowflake", "Snowflake", "SQL-P3", SQL,
                CLOUD_EMULATOR_OR_ACCOUNT, "\"", LIMIT_OFFSET, false, false, true, true, false, false,
                "Cloud warehouse requiring operator-configured stage and warehouse credentials",
                "Apache-2.0",
                List.of("Requires staging for bulk loads", "Apply scan/cost limits")),
            new SqlDialectProfile("bigquery", "Google BigQuery", "SQL-P3", SQL,
                CLOUD_EMULATOR_OR_ACCOUNT, "`", LIMIT_OFFSET, false, false, true, true, false, false,
                "Serverless warehouse requiring GCP auth, billing-aware limits, and staging",
                "Apache-2.0",
                List.of("Requires operator-configured staging", "Cost and quota throttling mandatory")),
            new SqlDialectProfile("redshift", "Amazon Redshift", "SQL-P3", SQL,
                CLOUD_EMULATOR_OR_ACCOUNT, "\"", LIMIT_OFFSET, false, true, true, true, false, false,
                "Cloud warehouse requiring S3/COPY staging profile",
                "Apache-2.0",
                List.of("Requires operator-configured S3 staging", "Distribution/sort keys require separate DDL")),
            new SqlDialectProfile("synapse", "Azure Synapse Analytics", "SQL-P3", SQL,
                CLOUD_EMULATOR_OR_ACCOUNT, "[", OFFSET_FETCH, false, false, true, true, false, false,
                "Cloud warehouse requiring PolyBase/COPY staging profile",
                "MIT",
                List.of("Requires Azure staging configuration", "Do not inherit SQL Server DDL")),
            new SqlDialectProfile("vertica", "Vertica", "SQL-P3", SQL,
                VENDOR_COMMERCIAL_ENV, "\"", LIMIT_OFFSET, false, false, true, false, false, false,
                "Commercial analytical DB requiring vendor test environment",
                "Commercial",
                List.of("Vendor environment and license required")),
            new SqlDialectProfile("greenplum", "Greenplum", "SQL-P3", SQL,
                DOCKER_OPEN_SOURCE, "\"", LIMIT_OFFSET, false, true, false, false, false, false,
                "Distributed PostgreSQL fork requiring distribution-key metadata profile",
                "Apache-2.0",
                List.of("Do not inherit PostgreSQL DDL without distribution keys")),
            new SqlDialectProfile("doris", "Apache Doris", "SQL-P3", SQL,
                DOCKER_OPEN_SOURCE, "`", LIMIT_OFFSET, false, false, true, false, false, false,
                "MPP analytical DB using MySQL protocol for queries and Stream Load for ingestion",
                "Apache-2.0",
                List.of("Do not assume OLTP INSERT performance or semantics")),
            new SqlDialectProfile("starrocks", "StarRocks", "SQL-P3", SQL,
                DOCKER_OPEN_SOURCE, "`", LIMIT_OFFSET, false, false, true, false, false, false,
                "MPP analytical DB using MySQL protocol for queries and Stream Load for ingestion",
                "Apache-2.0",
                List.of("Do not assume OLTP INSERT performance or semantics")),
            new SqlDialectProfile("singlestore", "SingleStore", "SQL-P3", SQL,
                VENDOR_COMMERCIAL_ENV, "`", LIMIT_OFFSET, false, true, false, false, false, false,
                "Distributed SQL engine requiring shard-key metadata profile",
                "LGPL-2.1",
                List.of("Vendor container/license required"))
        );
    }
}
