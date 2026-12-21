package com.innodaredevil.dbbridge.engine.schema;

/**
 * Provider-neutral logical data types for the canonical relational schema.
 * Vendor-specific names and attributes are preserved on {@link ColumnType}.
 */
public enum LogicalType {
    BOOLEAN,
    SMALL_INT,
    INTEGER,
    BIG_INT,
    DECIMAL,
    FLOAT,
    DOUBLE,
    CHAR,
    VARCHAR,
    TEXT,
    BINARY,
    VARBINARY,
    BLOB,
    DATE,
    TIME,
    TIMESTAMP,
    TIMESTAMPTZ,
    UUID,
    JSON,
    ARRAY,
    ENUM,
    OTHER
}
