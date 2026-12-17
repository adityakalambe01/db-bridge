package com.innodaredevil.dbbridge.engine.connector;

import java.util.Set;

public interface Connector {
    ConnectorMetadata metadata();

    Set<ConnectorCapability> implementedCapabilities();
}
