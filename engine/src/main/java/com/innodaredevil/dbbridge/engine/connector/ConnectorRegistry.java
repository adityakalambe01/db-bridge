package com.innodaredevil.dbbridge.engine.connector;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.ServiceConfigurationError;
import java.util.ServiceLoader;

public final class ConnectorRegistry {
    private final Map<String, ConnectorRegistration> registrationsById;
    private final List<ConnectorRegistration> registrations;

    private ConnectorRegistry(Collection<? extends Connector> connectors) {
        LinkedHashMap<String, ConnectorRegistration> byId = new LinkedHashMap<>();
        for (Connector connector : connectors) {
            ConnectorRegistration registration = validate(connector);
            String id = registration.metadata().id();
            if (byId.putIfAbsent(id, registration) != null) {
                throw new ConnectorRegistryException(
                    "Duplicate connector id '" + id + "'");
            }
        }
        registrationsById = Collections.unmodifiableMap(byId);
        registrations = List.copyOf(byId.values());
    }

    public static ConnectorRegistry load() {
        ClassLoader loader = Thread.currentThread().getContextClassLoader();
        return load(loader == null ? Connector.class.getClassLoader() : loader);
    }

    public static ConnectorRegistry load(ClassLoader classLoader) {
        if (classLoader == null) {
            throw new IllegalArgumentException("Connector class loader is required");
        }
        List<Connector> connectors = new ArrayList<>();
        try {
            ServiceLoader.load(Connector.class, classLoader).forEach(connectors::add);
        } catch (ServiceConfigurationError error) {
            throw new ConnectorRegistryException(
                "Failed to load a connector provider through ServiceLoader", error);
        }
        return new ConnectorRegistry(connectors);
    }

    public static ConnectorRegistry of(Collection<? extends Connector> connectors) {
        if (connectors == null) {
            throw new IllegalArgumentException("Connector collection is required");
        }
        return new ConnectorRegistry(connectors);
    }

    public List<ConnectorRegistration> all() {
        return registrations;
    }

    public Optional<ConnectorRegistration> findById(String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(registrationsById.get(id));
    }

    public List<ConnectorRegistration> byFamily(ConnectorFamily family) {
        if (family == null) {
            return List.of();
        }
        return registrations.stream()
            .filter(registration -> registration.metadata().family() == family)
            .toList();
    }

    public List<ConnectorRegistration> supporting(ConnectorCapability capability) {
        if (capability == null) {
            return List.of();
        }
        return registrations.stream()
            .filter(registration ->
                registration.implementedCapabilities().contains(capability))
            .toList();
    }

    public List<ConnectorRegistration> byFamilyAndCapability(
        ConnectorFamily family,
        ConnectorCapability capability
    ) {
        if (family == null || capability == null) {
            return List.of();
        }
        return registrations.stream()
            .filter(registration -> registration.metadata().family() == family)
            .filter(registration ->
                registration.implementedCapabilities().contains(capability))
            .toList();
    }

    private static ConnectorRegistration validate(Connector connector) {
        if (connector == null) {
            throw new ConnectorRegistryException("Connector provider cannot be null");
        }

        ConnectorMetadata metadata;
        try {
            metadata = connector.metadata();
        } catch (RuntimeException exception) {
            throw new ConnectorRegistryException(
                "Connector provider '" + connector.getClass().getName()
                    + "' failed to provide metadata",
                exception);
        }
        if (metadata == null) {
            throw new ConnectorRegistryException(
                "Connector provider '" + connector.getClass().getName()
                    + "' returned null metadata");
        }
        validateFamilyType(connector, metadata);
        var capabilities = validateCapabilities(connector, metadata);
        return new ConnectorRegistration(connector, metadata, capabilities);
    }

    private static void validateFamilyType(
        Connector connector,
        ConnectorMetadata metadata
    ) {
        Class<?> expectedType = switch (metadata.family()) {
            case SQL -> SqlConnector.class;
            case DOCUMENT -> DocumentConnector.class;
            case KEY_VALUE -> KeyValueConnector.class;
            case WIDE_COLUMN -> WideColumnConnector.class;
            case GRAPH -> GraphConnector.class;
            case SEARCH -> SearchConnector.class;
            case TIME_SERIES -> TimeSeriesConnector.class;
            case VECTOR -> VectorConnector.class;
        };
        if (!expectedType.isInstance(connector)) {
            throw new ConnectorRegistryException(
                "Connector '" + metadata.id() + "' declares family "
                    + metadata.family() + " but does not implement "
                    + expectedType.getSimpleName());
        }
    }

    private static Set<ConnectorCapability> validateCapabilities(
        Connector connector,
        ConnectorMetadata metadata
    ) {
        Set<ConnectorCapability> implemented;
        try {
            implemented = connector.implementedCapabilities();
        } catch (RuntimeException exception) {
            throw new ConnectorRegistryException(
                "Connector '" + metadata.id()
                    + "' failed to report implemented capabilities",
                exception);
        }
        if (implemented == null || implemented.stream().anyMatch(java.util.Objects::isNull)) {
            throw new ConnectorRegistryException(
                "Connector '" + metadata.id()
                    + "' returned invalid implemented capabilities");
        }
        var snapshot = Set.copyOf(implemented);
        List<String> mismatches = java.util.Arrays.stream(ConnectorCapability.values())
            .filter(capability ->
                capability.isDeclaredBy(metadata.capabilities())
                    != snapshot.contains(capability))
            .map(Enum::name)
            .toList();
        if (!mismatches.isEmpty()) {
            throw new ConnectorRegistryException(
                "Connector '" + metadata.id()
                    + "' capability metadata does not match implemented capabilities: "
                    + String.join(", ", mismatches));
        }
        return snapshot;
    }
}
