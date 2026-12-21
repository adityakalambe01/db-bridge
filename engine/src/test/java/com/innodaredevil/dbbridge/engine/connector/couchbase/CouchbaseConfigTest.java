package com.innodaredevil.dbbridge.engine.connector.couchbase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CouchbaseConfigTest {
    @Test
    void parsesDefaultsAndTlsSchemeMatching() {
        ConnectorConfig config = new ConnectorConfig(
            "couchbase",
            Map.of("connectionString", "couchbases://cluster.local",
                "bucket", "orders",
                "username", "admin"),
            new ConnectorConfig.SecretReference("cb-secret"),
            Duration.ofSeconds(5));
        CouchbaseConfig.Settings settings = CouchbaseConfig.parse(config, id -> "pw");

        assertEquals("orders", settings.bucket());
        assertEquals("_default", settings.scope());
        assertEquals("_default", settings.collection());
        assertTrue(settings.tlsEnabled());
        assertEquals(CouchbaseConfig.ConflictPolicy.UPSERT, settings.conflictPolicy());
    }

    @Test
    void rejectsSchemeMismatchAndMissingSecret() {
        assertThrows(ConnectorException.class, () -> CouchbaseConfig.parse(
            new ConnectorConfig("couchbase",
                Map.of("connectionString", "couchbase://localhost",
                    "bucket", "b", "username", "u", "tlsMode", "REQUIRED"),
                new ConnectorConfig.SecretReference("cb"), Duration.ofSeconds(5)), id -> "pw"));
        assertThrows(ConnectorException.class, () -> CouchbaseConfig.parse(
            new ConnectorConfig("couchbase",
                Map.of("connectionString", "couchbases://localhost",
                    "bucket", "b", "username", "u", "tlsMode", "DISABLED"),
                new ConnectorConfig.SecretReference("cb"), Duration.ofSeconds(5)), id -> "pw"));
        assertThrows(ConnectorException.class, () -> CouchbaseConfig.parse(
            new ConnectorConfig("couchbase",
                Map.of("connectionString", "couchbase://localhost",
                    "bucket", "b", "username", "u"),
                null, Duration.ofSeconds(5)), id -> "pw"));
    }

    @Test
    void quotesIdentifiersAndComputesDocumentSize() {
        assertEquals("`orders_2026`", CouchbaseConfig.quoteIdentifier("orders_2026"));
        assertThrows(ConnectorException.class,
            () -> CouchbaseConfig.quoteIdentifier("orders; DROP"));
        CouchbaseDocument doc = new CouchbaseDocument("doc::1", 42L, Map.of("name", "alpha"));
        assertTrue(doc.serializedSize() > 15);
    }

    @Test
    void translatesAuthAndConflictErrors() {
        assertEquals(ConnectorException.ErrorCategory.AUTHENTICATION,
            CouchbaseErrors.translate(
                new com.couchbase.client.core.error.AuthenticationFailureException("bad creds", null, null),
                "connect").category());
        assertEquals(ConnectorException.ErrorCategory.DATA,
            CouchbaseErrors.translate(
                new com.couchbase.client.core.error.DocumentExistsException(null),
                "insert").category());
    }
}
