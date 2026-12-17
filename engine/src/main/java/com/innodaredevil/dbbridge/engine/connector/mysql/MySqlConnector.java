package com.innodaredevil.dbbridge.engine.connector.mysql;

import com.innodaredevil.dbbridge.engine.connector.ConnectorCapabilities;
import com.innodaredevil.dbbridge.engine.connector.ConnectorCapability;
import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorFamily;
import com.innodaredevil.dbbridge.engine.connector.ConnectorMetadata;
import com.innodaredevil.dbbridge.engine.connector.SqlConnector;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

public final class MySqlConnector implements SqlConnector {
    private static final ConnectorCapabilities CAPABILITIES =
        new ConnectorCapabilities(true, true, true, true,
            false, false, true, true, false, true);

    private final Function<String, String> secretResolver;

    public MySqlConnector() {
        this(MySqlConfig.environmentSecretResolver());
    }

    public MySqlConnector(Function<String, String> secretResolver) {
        this.secretResolver = secretResolver == null
            ? MySqlConfig.environmentSecretResolver()
            : secretResolver;
    }

    @Override
    public ConnectorMetadata metadata() {
        return new ConnectorMetadata(
            "mysql",
            "MySQL",
            ConnectorFamily.SQL,
            "MySQL Connector/J",
            "9.2.0",
            "1",
            new ConnectorConfig.ConfigSchema(List.of(
                new ConnectorConfig.ConfigField(
                    "host", "Host", ConnectorConfig.FieldKind.HOST, true, false),
                new ConnectorConfig.ConfigField(
                    "port", "Port", ConnectorConfig.FieldKind.INTEGER, false, false),
                new ConnectorConfig.ConfigField(
                    "database", "Database", ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField(
                    "username", "Username", ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField(
                    "sslMode", "SSL mode", ConnectorConfig.FieldKind.STRING, false, false))),
            CAPABILITIES);
    }

    @Override
    public Set<ConnectorCapability> implementedCapabilities() {
        return Set.of(
            ConnectorCapability.CONNECTION_TEST,
            ConnectorCapability.DISCOVERY,
            ConnectorCapability.BOUNDED_READ,
            ConnectorCapability.BOUNDED_WRITE,
            ConnectorCapability.TRANSACTIONS,
            ConnectorCapability.BULK_OPERATIONS,
            ConnectorCapability.VALIDATION);
    }

    public void testConnection(ConnectorConfig config) {
        MySqlConfig.ConnectionSettings settings = MySqlConfig.settings(config, secretResolver);
        try (Connection connection =
                 DriverManager.getConnection(settings.url(), settings.properties())) {
            if (!connection.isValid((int) Math.max(1, settings.timeout().toSeconds()))) {
                throw new ConnectorException(
                    ConnectorException.ErrorCategory.CONNECTION,
                    "MYSQL_UNREACHABLE",
                    true,
                    "MySQL did not confirm a valid connection");
            }
        } catch (SQLException error) {
            throw MySqlCatalog.sqlError(error);
        }
    }

    public MySqlDiscovery discover(ConnectorConfig config) {
        return MySqlCatalog.discover(config, secretResolver);
    }

    public MySqlReader openReader(
        ConnectorConfig config, String namespace, String table
    ) {
        return new MySqlReader(config, secretResolver, namespace, table);
    }

    public MySqlWriter openWriter(
        ConnectorConfig config, String namespace, String table, List<String> columns
    ) {
        return new MySqlWriter(config, secretResolver, namespace, table, columns);
    }
}
