package com.innodaredevil.dbbridge.engine.connector.postgresql;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.sql.Types;
import org.junit.jupiter.api.Test;

class PostgreSqlCatalogTest {
    @Test
    void mapsCommonAndTimezoneAwareJdbcTypes() {
        assertEquals("VARCHAR", PostgreSqlCatalog.jdbcTypeName(Types.VARCHAR));
        assertEquals("CHAR", PostgreSqlCatalog.jdbcTypeName(Types.CHAR));
        assertEquals(
            "TIMESTAMP_WITH_TIMEZONE",
            PostgreSqlCatalog.jdbcTypeName(Types.TIMESTAMP_WITH_TIMEZONE));
        assertEquals("UNKNOWN", PostgreSqlCatalog.jdbcTypeName(Integer.MIN_VALUE));
    }
}
