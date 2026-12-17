package com.innodaredevil.dbbridge.engine.connector;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;

class ConnectorSdkTest {
    private final ObjectMapper objectMapper = new ObjectMapper()
        .registerModule(new JavaTimeModule())
        .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    @Test
    void rejectsContradictoryCapabilityDeclarations() {
        assertThrows(IllegalArgumentException.class, () ->
            new ConnectorCapabilities(false, true, false, false, false, false,
                false, false, false, false));
        assertThrows(IllegalArgumentException.class, () ->
            new ConnectorCapabilities(true, true, true, false, false, true,
                false, false, false, false));
        assertThrows(IllegalArgumentException.class, () ->
            new ConnectorCapabilities(true, true, false, false, false, false,
                false, false, true, false));
        assertThrows(IllegalArgumentException.class, () ->
            new ConnectorCapabilities(true, true, true, false, false, false,
                false, true, false, false));
    }

    @Test
    void validatesMetadataAndFamily() {
        ConnectorMetadata metadata = metadata(ConnectorFamily.SQL);
        assertEquals("postgresql", metadata.id());
        assertEquals(ConnectorFamily.SQL, metadata.family());
        assertThrows(IllegalArgumentException.class, () ->
            new ConnectorMetadata("INVALID!", "Name", ConnectorFamily.SQL,
                "Driver", "1", "1", schema(), capabilities()));
        ConnectorMetadata oneCharacterId = new ConnectorMetadata(
            "x", "Test", ConnectorFamily.VECTOR,
            "Test Driver", "1", "1", schema(), capabilities());
        assertEquals("x", oneCharacterId.id());
    }

    @Test
    void storesSecretsOnlyAsReferencesAndRedactsSerialization() throws Exception {
        ConnectorConfig config = new ConnectorConfig(
            "postgresql",
            Map.of("host", "db.internal", "ssl", "verify-full"),
            new ConnectorConfig.SecretReference("database-primary"),
            Duration.ofSeconds(30)
        );

        String json = objectMapper.writeValueAsString(config);
        assertTrue(json.contains("database-primary"));
        assertFalse(json.contains("password"));
        assertFalse(json.contains("super-secret"));
        assertThrows(IllegalArgumentException.class, () ->
            new ConnectorConfig("postgresql",
                Map.of("password", "super-secret"), null, Duration.ofSeconds(30)));
        assertThrows(IllegalArgumentException.class, () ->
            new ConnectorConfig("postgresql",
                Map.of("uri", "postgresql://user:super-secret@db"), null,
                Duration.ofSeconds(30)));
        assertThrows(IllegalArgumentException.class, () ->
            new ConnectorConfig("postgresql",
                Map.of("uri", "postgresql://db/?password=super-secret"), null,
                Duration.ofSeconds(30)));
        assertThrows(IllegalArgumentException.class, () ->
            new ConnectorConfig("sqlserver",
                Map.of("connectionString",
                    "jdbc:sqlserver://db;user=admin;password=super-secret"),
                null,
                Duration.ofSeconds(30)));
        assertThrows(IllegalArgumentException.class, () ->
            new ConnectorConfig("postgresql",
                Map.of("apiKey", "super-secret"), null, Duration.ofSeconds(30)));
        assertThrows(IllegalArgumentException.class, () ->
            new ConnectorConfig("aws", Map.of("access_key", "super-secret"),
                null, Duration.ofSeconds(30)));
    }

    @Test
    void redactsCredentialDetailsFromTypedErrors() {
        ConnectorException exception = new ConnectorException(
            ConnectorException.ErrorCategory.AUTHENTICATION,
            "28P01",
            false,
            "jdbc:postgresql://user:password@db/password=secret"
        );

        assertEquals("28P01", exception.vendorCode());
        assertFalse(exception.getMessage().contains("password"));
        assertFalse(exception.getMessage().contains("secret"));
        assertTrue(exception.getMessage().contains("<redacted>"));

        ConnectorException causeException = new ConnectorException(
            ConnectorException.ErrorCategory.CONNECTION,
            "28P01",
            true,
            "MongoDB connection failed",
            new RuntimeException("mongodb://admin:super-secret@db")
        );
        assertTrue(causeException.getCause() != null);
        assertFalse(causeException.getCause().getMessage().contains("admin"));
        assertFalse(causeException.getCause().getMessage().contains("super-secret"));
    }

    @Test
    void redactsJsonAndDatabaseUriCredentialFormats() {
        ConnectorException jsonException = new ConnectorException(
            ConnectorException.ErrorCategory.CONFIGURATION,
            null,
            false,
            "{\"password\":\"super-secret\",\"host\":\"db.internal\"}"
        );
        assertFalse(jsonException.getMessage().contains("super-secret"));
        assertTrue(jsonException.getMessage().contains("host"));

        for (String uri : List.of(
            "mongodb://admin:super-secret@db.internal",
            "cassandra://admin:super-secret@db.internal",
            "jdbc:postgresql://admin:super-secret@db.internal",
            "redis://:super-secret@db.internal"
        )) {
            ConnectorException uriException = new ConnectorException(
                ConnectorException.ErrorCategory.CONNECTION,
                null,
                true,
                uri
            );
            assertFalse(uriException.getMessage().contains("super-secret"));
            assertTrue(uriException.getMessage().contains("<redacted>"));
        }
    }

    @Test
    void validatesBatchBoundariesAndTimeouts() {
        assertThrows(IllegalArgumentException.class, () ->
            new ConnectorLifecycle.BatchLimit(0, 1024));
        assertThrows(IllegalArgumentException.class, () ->
            new ConnectorConfig("postgresql", Map.of(), null, Duration.ZERO));
        assertThrows(IllegalArgumentException.class, () ->
            new ConnectorConfig("postgresql", Map.of(" host", "db"), null,
                Duration.ofSeconds(30)));
        HashMap<String, String> optionsWithNull = new HashMap<>();
        optionsWithNull.put("host", null);
        assertThrows(IllegalArgumentException.class, () ->
            new ConnectorConfig("postgresql", optionsWithNull, null,
                Duration.ofSeconds(30)));
        assertThrows(IllegalArgumentException.class, () ->
            new ConnectorConfig.ConfigSchema(List.of(
                new ConnectorConfig.ConfigField("host", "Host",
                    ConnectorConfig.FieldKind.HOST, true, false),
                new ConnectorConfig.ConfigField("host", "Host 2",
                    ConnectorConfig.FieldKind.HOST, false, false))));
        assertThrows(IllegalArgumentException.class, () ->
            new ConnectorConfig.ConfigField("password", "Password",
                ConnectorConfig.FieldKind.STRING, true, false));
    }

    @Test
    void closesReadersAndWritersAndSupportsCancellation() {
        AtomicBoolean readerClosed = new AtomicBoolean();
        AtomicBoolean readerCancelled = new AtomicBoolean();
        ConnectorLifecycle.BoundedReader<String> reader =
            new ConnectorLifecycle.BoundedReader<>() {
                public List<String> readBatch(ConnectorLifecycle.BatchLimit limit) {
                    return List.of();
                }

                public void cancel() {
                    readerCancelled.set(true);
                }

                public void close() {
                    readerClosed.set(true);
                }
            };

        try (reader) {
            reader.cancel();
        }
        assertTrue(readerCancelled.get());
        assertTrue(readerClosed.get());
    }

    private ConnectorMetadata metadata(ConnectorFamily family) {
        return new ConnectorMetadata(
            "postgresql",
            "PostgreSQL",
            family,
            "PostgreSQL JDBC",
            "42.7",
            "1.0",
            schema(),
            capabilities()
        );
    }

    private ConnectorConfig.ConfigSchema schema() {
        return new ConnectorConfig.ConfigSchema(List.of(
            new ConnectorConfig.ConfigField("host", "Host",
                ConnectorConfig.FieldKind.HOST, true, false),
            new ConnectorConfig.ConfigField("password", "Password",
                ConnectorConfig.FieldKind.STRING, true, true)
        ));
    }

    private ConnectorCapabilities capabilities() {
        return new ConnectorCapabilities(
            true, true, true, true, true, true,
            true, true, true, true);
    }
}
