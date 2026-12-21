package com.innodaredevil.dbbridge.engine.connector.sqlprofile;

import static com.innodaredevil.dbbridge.engine.connector.ConnectorFamily.SQL;
import static com.innodaredevil.dbbridge.engine.connector.sqlprofile.SqlDialectProfile.PaginationStyle.LIMIT_OFFSET;
import static com.innodaredevil.dbbridge.engine.connector.sqlprofile.SqlDialectProfile.PaginationStyle.OFFSET_FETCH;
import static com.innodaredevil.dbbridge.engine.connector.sqlprofile.SqlDialectProfile.PaginationStyle.ROWNUM_OR_FETCH;
import static com.innodaredevil.dbbridge.engine.connector.sqlprofile.SqlDialectProfile.TestAccess.DOCKER_OPEN_SOURCE;
import static com.innodaredevil.dbbridge.engine.connector.sqlprofile.SqlDialectProfile.TestAccess.VENDOR_COMMERCIAL_ENV;

import java.util.List;

/**
 * SQL Phase 2 dialect profiles: distributed open-source and enterprise RDBMS.
 */
final class SqlPhase2Profiles {
    private SqlPhase2Profiles() {}

    static List<SqlDialectProfile> profiles() {
        return List.of(
            new SqlDialectProfile("cockroachdb", "CockroachDB", "SQL-P2", SQL,
                DOCKER_OPEN_SOURCE, "\"", LIMIT_OFFSET, false, true, false, false, false, true,
                "PostgreSQL wire compatible, but distributed DDL and 40001 retries differ from PostgreSQL",
                "BSL/Apache-2.0",
                List.of("Serialization retries required on SQLSTATE 40001", "Verify distributed DDL separately")),
            new SqlDialectProfile("tidb", "TiDB", "SQL-P2", SQL,
                DOCKER_OPEN_SOURCE, "`", LIMIT_OFFSET, false, true, false, false, false, true,
                "MySQL wire compatible, but TiKV/TiFlash DDL and optimistic txns differ from MySQL",
                "Apache-2.0",
                List.of("Optimistic/pessimistic txn retry semantics", "Do not inherit MySQL DDL support")),
            new SqlDialectProfile("yugabytedb", "YugabyteDB (YSQL)", "SQL-P2", SQL,
                DOCKER_OPEN_SOURCE, "\"", LIMIT_OFFSET, false, true, false, false, false, true,
                "YSQL is distinct from YCQL; PostgreSQL wire compatibility does not guarantee DDL parity",
                "Apache-2.0",
                List.of("YCQL belongs to the wide-column track", "Explicit distributed retry handling required")),
            new SqlDialectProfile("oceanbase", "OceanBase", "SQL-P2", SQL,
                DOCKER_OPEN_SOURCE, "`", LIMIT_OFFSET, false, true, false, false, false, false,
                "MySQL and Oracle compatibility modes must be configured and tested independently",
                "MulanPSL-2.0",
                List.of("Explicit deployment mode required", "Do not infer support from MySQL mode")),
            new SqlDialectProfile("firebird", "Firebird", "SQL-P2", SQL,
                DOCKER_OPEN_SOURCE, "\"", OFFSET_FETCH, false, true, false, false, false, false,
                "Distinct SQL engine requiring Jaybird driver and generator/domain metadata",
                "LGPL-2.1",
                List.of("Generator/identity and BLOB semantics require dedicated tests")),
            new SqlDialectProfile("oracle", "Oracle Database", "SQL-P2", SQL,
                VENDOR_COMMERCIAL_ENV, "\"", ROWNUM_OR_FETCH, false, true, false, false, false, false,
                "Enterprise RDBMS requiring licensed ojdbc driver and Oracle-specific LOB/NUMBER mapping",
                "Oracle Free Use",
                List.of("Requires vendor container/license acceptance", "Explicit NUMBER precision and TZ policy")),
            new SqlDialectProfile("db2", "IBM Db2", "SQL-P2", SQL,
                VENDOR_COMMERCIAL_ENV, "\"", OFFSET_FETCH, false, true, false, false, false, false,
                "Enterprise RDBMS with distinct catalog, edition, and JCC driver licensing",
                "IBM License",
                List.of("Vendor runtime verification required", "LOB streaming and decimal rules differ")),
            new SqlDialectProfile("sap-hana", "SAP HANA", "SQL-P2", SQL,
                VENDOR_COMMERCIAL_ENV, "\"", LIMIT_OFFSET, false, true, false, false, false, false,
                "Enterprise in-memory DB requiring ngdbc driver and licensed test environment",
                "SAP License",
                List.of("Redistribution restrictions apply", "Manual vendor test evidence required")),
            new SqlDialectProfile("sap-ase", "SAP ASE", "SQL-P2", SQL,
                VENDOR_COMMERCIAL_ENV, "\"", ROWNUM_OR_FETCH, false, true, false, false, false, false,
                "Legacy enterprise RDBMS requiring jConnect and separate metadata verification",
                "SAP License",
                List.of("Redistribution restrictions apply", "T-SQL lineage differs from SQL Server"))
        );
    }
}
