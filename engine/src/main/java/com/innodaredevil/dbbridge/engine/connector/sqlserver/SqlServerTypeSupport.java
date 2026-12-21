package com.innodaredevil.dbbridge.engine.connector.sqlserver;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;

final class SqlServerTypeSupport {
    private static final Set<String> SPATIAL_TYPES = Set.of("geometry", "geography");
    private static final Set<String> CLR_TYPES = Set.of("hierarchyid");
    private static final Set<String> SPECIAL_TYPES = Set.of("sql_variant", "xml");

    private SqlServerTypeSupport() {}

    static Optional<SqlServerDiscovery.TypeWarning> inspectColumnType(
        String schema, String table, String column, String nativeType, boolean isAssemblyType
    ) {
        if (nativeType == null || nativeType.isBlank()) {
            return Optional.empty();
        }
        String normalized = nativeType.trim().toLowerCase(Locale.ROOT);
        if (SPATIAL_TYPES.contains(normalized)) {
            return Optional.of(new SqlServerDiscovery.TypeWarning(
                schema, table, column, nativeType, "SQLSERVER_UNSUPPORTED_SPATIAL",
                "Spatial type '" + nativeType + "' is reported as native metadata only "
                    + "and must not be silently coerced"));
        }
        if (isAssemblyType || CLR_TYPES.contains(normalized)) {
            return Optional.of(new SqlServerDiscovery.TypeWarning(
                schema, table, column, nativeType, "SQLSERVER_UNSUPPORTED_CLR",
                "CLR type '" + nativeType + "' is reported as native metadata only "
                    + "and must not be silently coerced"));
        }
        if (SPECIAL_TYPES.contains(normalized)) {
            return Optional.of(new SqlServerDiscovery.TypeWarning(
                schema, table, column, nativeType, "SQLSERVER_SPECIAL_TYPE",
                "SQL Server type '" + nativeType + "' requires explicit conversion policy"));
        }
        return Optional.empty();
    }

    static Optional<SqlServerDiscovery.TypeWarning> inspectTemporalTable(
        String schema, String table, int temporalType
    ) {
        if (temporalType == 0) {
            return Optional.empty();
        }
        String role = temporalType == 1 ? "HISTORY_TABLE" : "SYSTEM_VERSIONED_TEMPORAL_TABLE";
        return Optional.of(new SqlServerDiscovery.TypeWarning(
            schema, table, "", role, "SQLSERVER_TEMPORAL_TABLE",
            "Temporal table semantics (" + role + ") are preserved in metadata only "
                + "and require explicit migration policy"));
    }
}
