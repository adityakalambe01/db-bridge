package com.innodaredevil.dbbridge.engine.connector;

import com.innodaredevil.dbbridge.engine.connector.mariadb.MariaDbConnector;
import com.innodaredevil.dbbridge.engine.connector.mongodb.MongoDbConnector;
import com.innodaredevil.dbbridge.engine.connector.mysql.MySqlConnector;
import com.innodaredevil.dbbridge.engine.connector.postgresql.PostgreSqlConnector;
import com.innodaredevil.dbbridge.engine.connector.sqlite.SqliteConnector;
import com.innodaredevil.dbbridge.engine.connector.sqlserver.SqlServerConnector;

public final class ConnectorDiscoveryService {
    private final ConnectorRegistry registry;

    public ConnectorDiscoveryService(ConnectorRegistry registry) {
        if (registry == null) {
            throw new IllegalArgumentException("Connector registry is required");
        }
        this.registry = registry;
    }

    public void testConnection(ConnectorConfig config) {
        if (config == null) {
            throw new IllegalArgumentException("Connector config is required");
        }
        ConnectorConfig pinned = ConnectionConfigNormalizer.validateConfig(config);
        var registration = registry.findById(config.connectorId())
            .orElseThrow(() -> new IllegalArgumentException(
                "Unknown connector: " + config.connectorId()));
        Connector connector = registration.connector();
        switch (config.connectorId()) {
            case "postgresql" -> ((PostgreSqlConnector) connector).testConnection(pinned);
            case "mysql" -> ((MySqlConnector) connector).testConnection(pinned);
            case "mariadb" -> ((MariaDbConnector) connector).testConnection(pinned);
            case "sqlite" -> ((SqliteConnector) connector).testConnection(pinned);
            case "sqlserver" -> ((SqlServerConnector) connector).testConnection(pinned);
            case "mongodb" -> ((MongoDbConnector) connector).testConnection(pinned);
            default -> throw new IllegalArgumentException(
                "Connection testing is not implemented for " + config.connectorId());
        }
    }

    public Object discover(ConnectorConfig config) {
        if (config == null) {
            throw new IllegalArgumentException("Connector config is required");
        }
        ConnectorConfig pinned = ConnectionConfigNormalizer.validateConfig(config);
        var registration = registry.findById(config.connectorId())
            .orElseThrow(() -> new IllegalArgumentException(
                "Unknown connector: " + config.connectorId()));
        Connector connector = registration.connector();
        return switch (config.connectorId()) {
            case "postgresql" -> ((PostgreSqlConnector) connector).discover(pinned);
            case "mysql" -> ((MySqlConnector) connector).discover(pinned);
            case "mariadb" -> ((MariaDbConnector) connector).discover(pinned);
            case "sqlite" -> ((SqliteConnector) connector).discover(pinned);
            case "sqlserver" -> ((SqlServerConnector) connector).discover(pinned);
            case "mongodb" -> ((MongoDbConnector) connector).discover(pinned);
            default -> throw new IllegalArgumentException(
                "Schema discovery is not implemented for " + config.connectorId());
        };
    }
}
