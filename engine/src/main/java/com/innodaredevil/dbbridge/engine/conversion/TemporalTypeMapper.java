package com.innodaredevil.dbbridge.engine.conversion;

import com.innodaredevil.dbbridge.engine.schema.ColumnType;
import com.innodaredevil.dbbridge.engine.schema.LogicalType;

/**
 * Maps temporal canonical types across PostgreSQL, MySQL, and SQLite with explicit warnings
 * when timezone or sub-second precision semantics differ.
 */
final class TemporalTypeMapper {
    private TemporalTypeMapper() {
    }

    static TypeMappingResult map(ColumnType source, String targetProvider) {
        LogicalType logical = source.logicalType();
        return switch (targetProvider) {
            case "postgresql" -> mapToPostgres(logical);
            case "mysql" -> mapToMySql(logical);
            case "sqlite" -> mapToSqlite(logical);
            default -> TypeMappingResult.unsupported(
                "UNSUPPORTED_TARGET_PROVIDER",
                "No temporal mapping defined for target provider: " + targetProvider);
        };
    }

    private static TypeMappingResult mapToPostgres(LogicalType logical) {
        return switch (logical) {
            case DATE -> TypeMappingResult.exact(ColumnType.of(LogicalType.DATE, "date"));
            case TIME -> TypeMappingResult.exact(ColumnType.of(LogicalType.TIME, "time"));
            case TIMESTAMP -> TypeMappingResult.exact(ColumnType.of(LogicalType.TIMESTAMP, "timestamp"));
            case TIMESTAMPTZ -> TypeMappingResult.exact(
                ColumnType.of(LogicalType.TIMESTAMPTZ, "timestamptz"));
            default -> null;
        };
    }

    private static TypeMappingResult mapToMySql(LogicalType logical) {
        return switch (logical) {
            case DATE -> TypeMappingResult.exact(ColumnType.of(LogicalType.DATE, "DATE"));
            case TIME -> TypeMappingResult.exact(ColumnType.of(LogicalType.TIME, "TIME(6)"));
            case TIMESTAMP -> TypeMappingResult.compatible(
                ColumnType.of(LogicalType.TIMESTAMP, "DATETIME(6)"),
                "DATETIME_RANGE",
                "Mapped to MySQL DATETIME(6); verify range (1000-01-01 to 9999-12-31)");
            case TIMESTAMPTZ -> TypeMappingResult.lossy(
                ColumnType.of(LogicalType.TIMESTAMP, "DATETIME(6)"),
                "TZ_OFFSET_NOT_PRESERVED",
                "MySQL DATETIME does not store original timezone offset; normalize to UTC");
            default -> null;
        };
    }

    private static TypeMappingResult mapToSqlite(LogicalType logical) {
        return switch (logical) {
            case DATE -> TypeMappingResult.compatible(
                ColumnType.of(LogicalType.TEXT, "TEXT"),
                "SQLITE_DATE_TEXT",
                "SQLite stores DATE as ISO-8601 TEXT");
            case TIME -> TypeMappingResult.compatible(
                ColumnType.of(LogicalType.TEXT, "TEXT"),
                "SQLITE_TIME_TEXT",
                "SQLite stores TIME as ISO-8601 TEXT");
            case TIMESTAMP -> TypeMappingResult.compatible(
                ColumnType.of(LogicalType.TEXT, "TEXT"),
                "SQLITE_TIMESTAMP_TEXT",
                "SQLite stores TIMESTAMP as ISO-8601 TEXT");
            case TIMESTAMPTZ -> TypeMappingResult.lossy(
                ColumnType.of(LogicalType.TEXT, "TEXT"),
                "SQLITE_TIMESTAMPTZ_TEXT",
                "SQLite stores TIMESTAMPTZ as TEXT without native timezone enforcement");
            default -> null;
        };
    }
}
