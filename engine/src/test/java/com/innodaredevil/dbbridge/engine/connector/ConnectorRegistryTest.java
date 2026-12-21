package com.innodaredevil.dbbridge.engine.connector;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

class ConnectorRegistryTest {
    @Test
    void discoversServiceProvidersAndIndexesTheirCapabilities() {
        ConnectorRegistry registry = ConnectorRegistry.load(
            getClass().getClassLoader());

        assertTrue(registry.all().size() >= 1);
        assertEquals("registry-test-sql",
            registry.findById("registry-test-sql").orElseThrow().metadata().id());
        assertTrue(registry.byFamily(ConnectorFamily.SQL).size() >= 1);
        assertTrue(registry.supporting(ConnectorCapability.DISCOVERY).size() >= 1);
        assertTrue(registry.byFamilyAndCapability(
            ConnectorFamily.SQL, ConnectorCapability.BOUNDED_READ).size() >= 1);
        ConnectorRegistration postgres =
            registry.findById("postgresql").orElseThrow();
        assertEquals(ConnectorFamily.SQL, postgres.metadata().family());
        assertTrue(postgres.implementedCapabilities()
            .contains(ConnectorCapability.BOUNDED_READ));
        assertTrue(postgres.implementedCapabilities()
            .contains(ConnectorCapability.BOUNDED_WRITE));
        ConnectorRegistration mysql = registry.findById("mysql").orElseThrow();
        assertEquals(ConnectorFamily.SQL, mysql.metadata().family());
        assertTrue(mysql.implementedCapabilities()
            .contains(ConnectorCapability.BOUNDED_READ));
        assertTrue(mysql.implementedCapabilities()
            .contains(ConnectorCapability.BOUNDED_WRITE));
        ConnectorRegistration mariadb = registry.findById("mariadb").orElseThrow();
        assertEquals(ConnectorFamily.SQL, mariadb.metadata().family());
        assertTrue(mariadb.implementedCapabilities()
            .contains(ConnectorCapability.BOUNDED_READ));
        assertTrue(mariadb.implementedCapabilities()
            .contains(ConnectorCapability.BOUNDED_WRITE));
        ConnectorRegistration sqlserver = registry.findById("sqlserver").orElseThrow();
        assertEquals(ConnectorFamily.SQL, sqlserver.metadata().family());
        assertTrue(sqlserver.implementedCapabilities()
            .contains(ConnectorCapability.BOUNDED_READ));
        assertTrue(sqlserver.implementedCapabilities()
            .contains(ConnectorCapability.BOUNDED_WRITE));
        assertTrue(registry.supporting(ConnectorCapability.INDEXES).isEmpty());
        ConnectorRegistration mongo =
            registry.findById("mongodb").orElseThrow();
        assertEquals(ConnectorFamily.DOCUMENT, mongo.metadata().family());
        assertTrue(mongo.implementedCapabilities()
            .contains(ConnectorCapability.DISCOVERY));
        assertTrue(mongo.implementedCapabilities()
            .contains(ConnectorCapability.BOUNDED_READ));
        assertTrue(mongo.implementedCapabilities()
            .contains(ConnectorCapability.BOUNDED_WRITE));
        assertTrue(registry.byFamilyAndCapability(
            ConnectorFamily.DOCUMENT,
            ConnectorCapability.DISCOVERY).contains(mongo));
        ConnectorRegistration redis =
            registry.findById("redis").orElseThrow();
        assertEquals(ConnectorFamily.KEY_VALUE, redis.metadata().family());
        assertTrue(redis.implementedCapabilities()
            .contains(ConnectorCapability.BOUNDED_READ));
        assertTrue(redis.implementedCapabilities()
            .contains(ConnectorCapability.BOUNDED_WRITE));
        assertFalse(redis.implementedCapabilities()
            .contains(ConnectorCapability.CHECKPOINTING));
        ConnectorRegistration couchdb =
            registry.findById("couchdb").orElseThrow();
        assertEquals(ConnectorFamily.DOCUMENT, couchdb.metadata().family());
        assertTrue(couchdb.implementedCapabilities()
            .contains(ConnectorCapability.BULK_OPERATIONS));
        assertFalse(couchdb.implementedCapabilities()
            .contains(ConnectorCapability.SCHEMA_DDL));
        ConnectorRegistration cassandra =
            registry.findById("cassandra").orElseThrow();
        assertEquals(ConnectorFamily.WIDE_COLUMN, cassandra.metadata().family());
        assertTrue(cassandra.implementedCapabilities()
            .contains(ConnectorCapability.DISCOVERY));
        assertFalse(cassandra.implementedCapabilities()
            .contains(ConnectorCapability.CHECKPOINTING));
        ConnectorRegistration dynamodb =
            registry.findById("dynamodb").orElseThrow();
        assertEquals(ConnectorFamily.DOCUMENT, dynamodb.metadata().family());
        assertTrue(dynamodb.implementedCapabilities()
            .contains(ConnectorCapability.BULK_OPERATIONS));
        assertFalse(dynamodb.implementedCapabilities()
            .contains(ConnectorCapability.SCHEMA_DDL));
        ConnectorRegistration couchbase =
            registry.findById("couchbase").orElseThrow();
        assertEquals(ConnectorFamily.DOCUMENT, couchbase.metadata().family());
        assertTrue(couchbase.implementedCapabilities()
            .contains(ConnectorCapability.BOUNDED_READ));
        assertFalse(couchbase.implementedCapabilities()
            .contains(ConnectorCapability.TRANSACTIONS));
        assertFalse(couchbase.implementedCapabilities()
            .contains(ConnectorCapability.INDEXES));
        assertFalse(registry.findById("missing-provider").isPresent());
    }

    @Test
    void rejectsDuplicateIdsAndMissingMetadata() {
        RegistryTestSqlConnector connector = new RegistryTestSqlConnector();
        ConnectorRegistryException duplicate = assertThrows(
            ConnectorRegistryException.class,
            () -> ConnectorRegistry.of(List.of(connector, connector)));
        assertTrue(duplicate.getMessage().contains("Duplicate connector id"));

        ConnectorRegistryException missing = assertThrows(
            ConnectorRegistryException.class,
            () -> ConnectorRegistry.of(List.of(new MissingMetadataConnector())));
        assertTrue(missing.getMessage().contains("returned null metadata"));
    }

    @Test
    void rejectsFamilyAndCapabilityDeclarationsThatDoNotMatchProvider() {
        ConnectorRegistryException familyMismatch = assertThrows(
            ConnectorRegistryException.class,
            () -> ConnectorRegistry.of(List.of(new WrongFamilyConnector())));
        assertTrue(familyMismatch.getMessage().contains("does not implement SqlConnector"));

        ConnectorRegistryException capabilityMismatch = assertThrows(
            ConnectorRegistryException.class,
            () -> ConnectorRegistry.of(List.of(new WrongCapabilitiesConnector())));
        assertTrue(capabilityMismatch.getMessage().contains("capability metadata"));

        ConnectorRegistryException capabilityFailure = assertThrows(
            ConnectorRegistryException.class,
            () -> ConnectorRegistry.of(List.of(new FailingCapabilitiesConnector())));
        assertTrue(capabilityFailure.getMessage().contains("failed to report"));
    }

    @Test
    void snapshotsCapabilitiesAndDoesNotEagerlyLoadOptionalDriver() {
        ConnectorRegistry registry = ConnectorRegistry.of(
            List.of(new RegistryTestSqlConnector()));
        ConnectorRegistration registration = registry.all().getFirst();

        assertEquals("Optional test driver",
            registration.metadata().driverName());
        assertThrows(UnsupportedOperationException.class, () ->
            registration.implementedCapabilities().add(ConnectorCapability.INDEXES));
    }

    private static final class MissingMetadataConnector implements SqlConnector {
        @Override
        public ConnectorMetadata metadata() {
            return null;
        }

        @Override
        public Set<ConnectorCapability> implementedCapabilities() {
            return Set.of();
        }
    }

    private static final class WrongFamilyConnector implements Connector {
        @Override
        public ConnectorMetadata metadata() {
            return new RegistryTestSqlConnector().metadata();
        }

        @Override
        public Set<ConnectorCapability> implementedCapabilities() {
            return new RegistryTestSqlConnector().implementedCapabilities();
        }
    }

    private static final class WrongCapabilitiesConnector extends RegistryTestSqlConnector {
        @Override
        public Set<ConnectorCapability> implementedCapabilities() {
            return Set.of(ConnectorCapability.CONNECTION_TEST);
        }
    }

    private static final class FailingCapabilitiesConnector extends RegistryTestSqlConnector {
        @Override
        public Set<ConnectorCapability> implementedCapabilities() {
            throw new IllegalStateException("Provider capability initialization failed");
        }
    }
}
