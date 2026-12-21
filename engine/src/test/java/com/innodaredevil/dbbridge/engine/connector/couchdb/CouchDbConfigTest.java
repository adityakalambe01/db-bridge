package com.innodaredevil.dbbridge.engine.connector.couchdb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CouchDbConfigTest {
    @Test
    void parsesDefaultsAndValidDatabaseNames() {
        ConnectorConfig config = new ConnectorConfig(
            "couchdb", Map.of("host", "localhost", "database", "orders_2026"),
            null, Duration.ofSeconds(5));
        CouchDbConfig.Settings settings = CouchDbConfig.parse(config, id -> null);

        assertEquals("http://localhost:5984", settings.baseUri().toString());
        assertEquals("orders_2026", settings.database());
        assertEquals(200, settings.pageSize());
        assertEquals(CouchDbConfig.AttachmentPolicy.OMIT, settings.attachmentPolicy());
        assertEquals(CouchDbConfig.RevisionPolicy.STRIP_REV, settings.revisionPolicy());
        assertEquals(CouchDbConfig.ConflictPolicy.FAIL_ON_CONFLICT, settings.conflictPolicy());
    }

    @Test
    void rejectsInvalidDatabaseNamesAndOptions() {
        assertThrows(ConnectorException.class, () -> CouchDbConfig.parse(
            new ConnectorConfig("couchdb",
                Map.of("host", "localhost", "database", "INVALID_UPPER"),
                null, Duration.ofSeconds(5)), id -> null));
        assertThrows(ConnectorException.class, () -> CouchDbConfig.parse(
            new ConnectorConfig("couchdb",
                Map.of("host", "localhost", "database", "db", "pageSize", "0"),
                null, Duration.ofSeconds(5)), id -> null));
        assertThrows(ConnectorException.class, () -> CouchDbConfig.parse(
            new ConnectorConfig("couchdb",
                Map.of("host", "localhost", "database", "db", "extra", "1"),
                null, Duration.ofSeconds(5)), id -> null));
    }

    @Test
    void enforcesAuthAndTlsRules() {
        assertThrows(ConnectorException.class, () -> CouchDbConfig.parse(
            new ConnectorConfig("couchdb",
                Map.of("host", "localhost", "database", "db", "username", "admin"),
                null, Duration.ofSeconds(5)), id -> null));
        assertThrows(ConnectorException.class, () -> CouchDbConfig.parse(
            new ConnectorConfig("couchdb",
                Map.of("host", "localhost", "database", "db", "tlsCAFile", "/tmp/ca.pem"),
                null, Duration.ofSeconds(5)), id -> null));
        ConnectorConfig tlsConfig = new ConnectorConfig(
            "couchdb",
            Map.of("host", "couch.example", "database", "db", "tlsMode", "REQUIRED"),
            null, Duration.ofSeconds(5));
        assertEquals("https://couch.example:5984",
            CouchDbConfig.parse(tlsConfig, id -> null).baseUri().toString());
    }

    @Test
    void mapsHttpStatusCodesToTypedCategories() {
        assertEquals(ConnectorException.ErrorCategory.AUTHENTICATION,
            CouchDbErrors.fromStatus(401, "read").category());
        assertEquals(ConnectorException.ErrorCategory.AUTHORIZATION,
            CouchDbErrors.fromStatus(403, "read").category());
        assertEquals(ConnectorException.ErrorCategory.DATA,
            CouchDbErrors.fromStatus(409, "write").category());
        assertEquals(ConnectorException.ErrorCategory.CONNECTION,
            CouchDbErrors.fromStatus(503, "read").category());
        assertTrue(CouchDbErrors.fromStatus(429, "read").retryable());
    }
}
