package com.innodaredevil.dbbridge.engine.connector;

import java.util.Set;

public class RegistryTestSqlConnector implements SqlConnector {
    public RegistryTestSqlConnector() {
    }

    @Override
    public ConnectorMetadata metadata() {
        return new ConnectorMetadata(
            "registry-test-sql",
            "Registry test SQL",
            ConnectorFamily.SQL,
            "Optional test driver",
            "1.0",
            "1.0",
            new ConnectorConfig.ConfigSchema(java.util.List.of(
                new ConnectorConfig.ConfigField(
                    "host",
                    "Host",
                    ConnectorConfig.FieldKind.HOST,
                    true,
                    false))),
            new ConnectorCapabilities(
                true, true, true, true, false, false,
                false, false, true, true));
    }

    @Override
    public Set<ConnectorCapability> implementedCapabilities() {
        return Set.of(
            ConnectorCapability.CONNECTION_TEST,
            ConnectorCapability.DISCOVERY,
            ConnectorCapability.BOUNDED_READ,
            ConnectorCapability.BOUNDED_WRITE,
            ConnectorCapability.CHECKPOINTING,
            ConnectorCapability.VALIDATION);
    }
}
