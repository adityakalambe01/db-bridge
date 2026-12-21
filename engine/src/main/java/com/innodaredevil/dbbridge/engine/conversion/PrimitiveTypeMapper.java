package com.innodaredevil.dbbridge.engine.conversion;

import com.innodaredevil.dbbridge.engine.schema.ColumnType;
import com.innodaredevil.dbbridge.engine.schema.LogicalType;

/**
 * Maps primitive, binary, UUID, JSON, enum, and array canonical types across
 * PostgreSQL, MySQL, and SQLite.
 */
final class PrimitiveTypeMapper {
    private PrimitiveTypeMapper() {
    }

    static TypeMappingResult map(ColumnType source, String targetProvider) {
        return switch (targetProvider) {
            case "postgresql" -> mapToPostgres(source);
            case "mysql" -> mapToMySql(source);
            case "sqlite" -> mapToSqlite(source);
            default -> TypeMappingResult.unsupported(
                "UNSUPPORTED_TARGET_PROVIDER",
                "No primitive mapping defined for target provider: " + targetProvider);
        };
    }

    private static TypeMappingResult mapToPostgres(ColumnType s) {
        return switch (s.logicalType()) {
            case BOOLEAN -> TypeMappingResult.exact(ColumnType.of(LogicalType.BOOLEAN, "boolean"));
            case SMALL_INT -> TypeMappingResult.exact(ColumnType.of(LogicalType.SMALL_INT, "smallint"));
            case INTEGER -> TypeMappingResult.exact(ColumnType.of(LogicalType.INTEGER, "integer"));
            case BIG_INT -> TypeMappingResult.exact(ColumnType.of(LogicalType.BIG_INT, "bigint"));
            case DECIMAL -> mapDecimal(s, "numeric");
            case FLOAT -> TypeMappingResult.exact(ColumnType.of(LogicalType.FLOAT, "real"));
            case DOUBLE -> TypeMappingResult.exact(ColumnType.of(LogicalType.DOUBLE, "double precision"));
            case CHAR -> TypeMappingResult.exact(sizedOrDefault(LogicalType.CHAR, "char", s.length(), 1));
            case VARCHAR -> TypeMappingResult.exact(
                s.length() == null ? ColumnType.of(LogicalType.VARCHAR, "varchar")
                    : ColumnType.sized(LogicalType.VARCHAR, "varchar(" + s.length() + ")", s.length()));
            case TEXT -> TypeMappingResult.exact(ColumnType.of(LogicalType.TEXT, "text"));
            case BINARY, VARBINARY, BLOB -> TypeMappingResult.exact(
                ColumnType.of(LogicalType.BLOB, "bytea"));
            case UUID -> TypeMappingResult.exact(ColumnType.of(LogicalType.UUID, "uuid"));
            case JSON -> TypeMappingResult.exact(ColumnType.of(LogicalType.JSON, "jsonb"));
            case ENUM -> TypeMappingResult.compatible(
                ColumnType.of(LogicalType.TEXT, "text"),
                "ENUM_TO_TEXT",
                "Mapped enum to TEXT; add CHECK constraint if strict values are required");
            case ARRAY -> s.elementType() == null
                ? TypeMappingResult.unsupported("ARRAY_MISSING_ELEMENT", "Array element type is missing")
                : TypeMappingResult.compatible(
                    ColumnType.array(s.elementType().nativeType() + "[]", s.elementType()),
                    "ARRAY_MAPPED",
                    "Mapped array column; verify target element type compatibility");
            case OTHER -> TypeMappingResult.unsupported(
                "UNSUPPORTED_NATIVE_TYPE", "No mapping for native type: " + s.nativeType());
            default -> null;
        };
    }

    private static TypeMappingResult mapToMySql(ColumnType s) {
        return switch (s.logicalType()) {
            case BOOLEAN -> TypeMappingResult.compatible(
                ColumnType.of(LogicalType.BOOLEAN, "BOOLEAN"),
                "MYSQL_BOOLEAN_TINYINT",
                "MySQL represents BOOLEAN as TINYINT(1)");
            case SMALL_INT -> TypeMappingResult.exact(ColumnType.of(LogicalType.SMALL_INT, "SMALLINT"));
            case INTEGER -> TypeMappingResult.exact(ColumnType.of(LogicalType.INTEGER, "INT"));
            case BIG_INT -> TypeMappingResult.exact(ColumnType.of(LogicalType.BIG_INT, "BIGINT"));
            case DECIMAL -> s.precision() != null && s.precision() > 65
                ? TypeMappingResult.lossy(
                    ColumnType.decimal("DECIMAL(65," + Math.min(safeScale(s), 30) + ")", 65,
                        Math.min(safeScale(s), 30)),
                    "DECIMAL_PRECISION_NARROWED",
                    "MySQL DECIMAL supports at most 65 digits; precision narrowed from " + s.precision())
                : mapDecimal(s, "DECIMAL");
            case FLOAT -> TypeMappingResult.exact(ColumnType.of(LogicalType.FLOAT, "FLOAT"));
            case DOUBLE -> TypeMappingResult.exact(ColumnType.of(LogicalType.DOUBLE, "DOUBLE"));
            case CHAR -> TypeMappingResult.exact(sizedOrDefault(LogicalType.CHAR, "CHAR", s.length(), 1));
            case VARCHAR -> s.length() != null && s.length() > 16383
                ? TypeMappingResult.compatible(
                    ColumnType.of(LogicalType.TEXT, "LONGTEXT"),
                    "VARCHAR_TO_LONGTEXT",
                    "VARCHAR length exceeds typical MySQL utf8mb4 row limit; mapped to LONGTEXT")
                : TypeMappingResult.exact(sizedOrDefault(LogicalType.VARCHAR, "VARCHAR", s.length(), 255));
            case TEXT -> TypeMappingResult.exact(ColumnType.of(LogicalType.TEXT, "LONGTEXT"));
            case BINARY, VARBINARY, BLOB -> TypeMappingResult.exact(
                ColumnType.of(LogicalType.BLOB, "LONGBLOB"));
            case UUID -> TypeMappingResult.compatible(
                ColumnType.sized(LogicalType.CHAR, "CHAR(36)", 36),
                "UUID_TO_CHAR36",
                "MySQL stores UUID as CHAR(36)");
            case JSON -> TypeMappingResult.exact(ColumnType.of(LogicalType.JSON, "JSON"));
            case ENUM -> TypeMappingResult.compatible(
                ColumnType.sized(LogicalType.VARCHAR, "VARCHAR(255)", 255),
                "ENUM_TO_VARCHAR",
                "Mapped enum to VARCHAR(255); original values preserved in schema metadata");
            case ARRAY -> TypeMappingResult.lossy(
                ColumnType.of(LogicalType.JSON, "JSON"),
                "ARRAY_TO_JSON",
                "MySQL has no native array type; column mapped to JSON");
            case OTHER -> TypeMappingResult.unsupported(
                "UNSUPPORTED_NATIVE_TYPE", "No mapping for native type: " + s.nativeType());
            default -> null;
        };
    }

    private static TypeMappingResult mapToSqlite(ColumnType s) {
        return switch (s.logicalType()) {
            case BOOLEAN -> TypeMappingResult.compatible(
                ColumnType.of(LogicalType.INTEGER, "INTEGER"),
                "SQLITE_BOOLEAN_INT",
                "SQLite stores booleans as INTEGER 0/1");
            case SMALL_INT, INTEGER, BIG_INT -> TypeMappingResult.exact(
                ColumnType.of(s.logicalType(), "INTEGER"));
            case DECIMAL -> TypeMappingResult.lossy(
                ColumnType.of(LogicalType.DECIMAL, "NUMERIC"),
                "SQLITE_DECIMAL_AFFINITY",
                "SQLite NUMERIC affinity does not strictly enforce DECIMAL precision/scale");
            case FLOAT, DOUBLE -> TypeMappingResult.exact(ColumnType.of(s.logicalType(), "REAL"));
            case CHAR, VARCHAR, TEXT -> TypeMappingResult.compatible(
                ColumnType.of(LogicalType.TEXT, "TEXT"),
                "SQLITE_TEXT_AFFINITY",
                "SQLite does not enforce character length limits on TEXT");
            case BINARY, VARBINARY, BLOB -> TypeMappingResult.exact(
                ColumnType.of(LogicalType.BLOB, "BLOB"));
            case UUID -> TypeMappingResult.compatible(
                ColumnType.of(LogicalType.TEXT, "TEXT"),
                "SQLITE_UUID_TEXT",
                "SQLite stores UUID as TEXT");
            case JSON -> TypeMappingResult.lossy(
                ColumnType.of(LogicalType.TEXT, "TEXT"),
                "SQLITE_JSON_TEXT",
                "SQLite stores JSON as TEXT without binary JSONB indexing");
            case ENUM -> TypeMappingResult.compatible(
                ColumnType.of(LogicalType.TEXT, "TEXT"),
                "ENUM_TO_TEXT",
                "Mapped enum to TEXT in SQLite");
            case ARRAY -> TypeMappingResult.lossy(
                ColumnType.of(LogicalType.TEXT, "TEXT"),
                "ARRAY_TO_JSON_TEXT",
                "SQLite has no native array type; column serialized as JSON TEXT");
            case OTHER -> TypeMappingResult.unsupported(
                "UNSUPPORTED_NATIVE_TYPE", "No mapping for native type: " + s.nativeType());
            default -> null;
        };
    }

    private static TypeMappingResult mapDecimal(ColumnType source, String keyword) {
        if (source.precision() == null) {
            return TypeMappingResult.exact(ColumnType.of(LogicalType.DECIMAL, keyword));
        }
        int scale = safeScale(source);
        return TypeMappingResult.exact(
            ColumnType.decimal(keyword + "(" + source.precision() + "," + scale + ")",
                source.precision(), scale));
    }

    private static int safeScale(ColumnType source) {
        return source.scale() == null ? 0 : source.scale();
    }

    private static ColumnType sizedOrDefault(
        LogicalType logical,
        String keyword,
        Integer length,
        int defaultLength
    ) {
        int resolved = length == null ? defaultLength : length;
        return ColumnType.sized(logical, keyword + "(" + resolved + ")", resolved);
    }
}
