package com.innodaredevil.dbbridge.engine.connector.postgresql;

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
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

public final class PostgreSqlConnector implements SqlConnector {
    private static final ConnectorCapabilities CAPABILITIES =
        new ConnectorCapabilities(true, true, true, true, false, false,
            true, true, false, true);

    private final Function<String, String> secretResolver;

    public PostgreSqlConnector() {
        this(PostgreSqlConfig.environmentSecretResolver());
    }

    public PostgreSqlConnector(Function<String, String> secretResolver) {
        this.secretResolver = secretResolver == null
            ? PostgreSqlConfig.environmentSecretResolver()
            : secretResolver;
    }

    @Override
    public ConnectorMetadata metadata() {
        return new ConnectorMetadata(
            "postgresql",
            "PostgreSQL",
            ConnectorFamily.SQL,
            "PostgreSQL JDBC",
            "42.7.8",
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
                    "ssl", "Use SSL", ConnectorConfig.FieldKind.BOOLEAN, false, false),
                new ConnectorConfig.ConfigField(
                    "sslmode", "SSL mode", ConnectorConfig.FieldKind.STRING, false, false))),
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
        PostgreSqlConfig.ConnectionSettings settings =
            PostgreSqlConfig.settings(config, secretResolver);
        try (Connection connection =
                 DriverManager.getConnection(settings.url(), settings.properties())) {
            if (!connection.isValid((int) settings.timeout().toSeconds())) {
                throw new ConnectorException(
                    ConnectorException.ErrorCategory.CONNECTION,
                    "POSTGRES_UNREACHABLE",
                    true,
                    "PostgreSQL did not confirm a valid connection");
            }
        } catch (SQLException error) {
            throw PostgreSqlCatalog.sqlError(error);
        }
    }

    public PostgreSqlDiscovery discover(ConnectorConfig config) {
        return PostgreSqlCatalog.discover(config, secretResolver);
    }

    public PostgreSqlReader openReader(
        ConnectorConfig config,
        String namespace,
        String table
    ) {
        return new PostgreSqlReader(config, secretResolver, namespace, table);
    }

    public PostgreSqlWriter openWriter(
        ConnectorConfig config,
        String namespace,
        String table,
        List<String> columns
    ) {
        return new PostgreSqlWriter(
            config, secretResolver, namespace, table, columns);
    }
}
