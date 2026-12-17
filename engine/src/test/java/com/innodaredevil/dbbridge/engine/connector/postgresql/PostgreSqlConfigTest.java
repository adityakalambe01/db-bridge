package com.innodaredevil.dbbridge.engine.connector.postgresql;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PostgreSqlConfigTest {
    @Test
    void rejectsMalformedSslBoolean() {
        ConnectorException error = assertThrows(ConnectorException.class,
            () -> PostgreSqlConfig.settings(config(Map.of("ssl", "yes")), id -> "secret"));
        assertEquals(ConnectorException.ErrorCategory.CONFIGURATION, error.category());
        assertThrows(ConnectorException.class,
            () -> PostgreSqlConfig.settings(config(Map.of("ssl", " ")), id -> "secret"));
    }

    @Test
    void rejectsUnsupportedSslMode() {
        ConnectorException error = assertThrows(ConnectorException.class,
            () -> PostgreSqlConfig.settings(
                config(Map.of("sslmode", "verify-host")), id -> "secret"));
        assertEquals(ConnectorException.ErrorCategory.CONFIGURATION, error.category());
    }

    @Test
    void acceptsCaseInsensitiveSslSettings() {
        var settings = PostgreSqlConfig.settings(
            config(Map.of("ssl", "TrUe", "sslmode", "VERIFY-FULL")), id -> "secret");
        assertEquals("true", settings.properties().getProperty("ssl"));
        assertEquals("verify-full", settings.properties().getProperty("sslmode"));
    }

    private ConnectorConfig config(Map<String, String> extraOptions) {
        Map<String, String> options = new HashMap<>(Map.of(
            "host", "localhost",
            "database", "db",
            "username", "user"));
        options.putAll(extraOptions);
        return new ConnectorConfig(
            "postgresql",
            options,
            new ConnectorConfig.SecretReference("db-password"),
            Duration.ofSeconds(5));
    }
}
