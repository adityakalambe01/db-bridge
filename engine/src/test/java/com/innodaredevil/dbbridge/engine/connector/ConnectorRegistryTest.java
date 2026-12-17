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

        assertEquals(1, registry.all().size());
        assertEquals("registry-test-sql",
            registry.findById("registry-test-sql").orElseThrow().metadata().id());
        assertEquals(1, registry.byFamily(ConnectorFamily.SQL).size());
        assertEquals(1,
            registry.supporting(ConnectorCapability.DISCOVERY).size());
        assertEquals(1, registry.byFamilyAndCapability(
            ConnectorFamily.SQL,
            ConnectorCapability.BOUNDED_READ).size());
        assertTrue(registry.supporting(ConnectorCapability.INDEXES).isEmpty());
        assertTrue(registry.byFamilyAndCapability(
            ConnectorFamily.DOCUMENT,
            ConnectorCapability.DISCOVERY).isEmpty());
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
