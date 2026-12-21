package com.innodaredevil.dbbridge.engine.connector.sqlserver;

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

public final class SqlServerConnector implements SqlConnector {
    private static final ConnectorCapabilities CAPABILITIES =
        new ConnectorCapabilities(true, true, true, true,
            false, false, true, true, false, true);

    private final Function<String, String> secretResolver;

    public SqlServerConnector() {
        this(SqlServerConfig.environmentSecretResolver());
    }

    public SqlServerConnector(Function<String, String> secretResolver) {
        this.secretResolver = secretResolver == null
            ? SqlServerConfig.environmentSecretResolver()
            : secretResolver;
    }

    @Override
    public ConnectorMetadata metadata() {
        return new ConnectorMetadata(
            "sqlserver",
            "Microsoft SQL Server",
            ConnectorFamily.SQL,
            "Microsoft JDBC Driver for SQL Server",
            "13.6.3.jre11",
            "1",
            new ConnectorConfig.ConfigSchema(List.of(
                new ConnectorConfig.ConfigField(
                    "host", "Host", ConnectorConfig.FieldKind.HOST, true, false),
                new ConnectorConfig.ConfigField(
                    "port", "Port", ConnectorConfig.FieldKind.INTEGER, false, false),
                new ConnectorConfig.ConfigField(
                    "database", "Database", ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField(
                    "schema", "Schema", ConnectorConfig.FieldKind.STRING, false, false),
                new ConnectorConfig.ConfigField(
                    "authMode", "Authentication mode", ConnectorConfig.FieldKind.STRING, false, false),
                new ConnectorConfig.ConfigField(
                    "username", "Username", ConnectorConfig.FieldKind.STRING, false, false),
                new ConnectorConfig.ConfigField(
                    "encrypt", "TLS encryption", ConnectorConfig.FieldKind.STRING, false, false),
                new ConnectorConfig.ConfigField(
                    "trustServerCertificate", "Trust server certificate",
                    ConnectorConfig.FieldKind.BOOLEAN, false, false),
                new ConnectorConfig.ConfigField(
                    "applicationName", "Application name",
                    ConnectorConfig.FieldKind.STRING, false, false))),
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
        SqlServerConfig.ConnectionSettings settings =
            SqlServerConfig.settings(config, secretResolver);
        try (Connection connection =
                 DriverManager.getConnection(settings.url(), settings.properties())) {
            if (!connection.isValid((int) Math.max(1, settings.timeout().toSeconds()))) {
                throw new ConnectorException(
                    ConnectorException.ErrorCategory.CONNECTION,
                    "SQLSERVER_UNREACHABLE",
                    true,
                    "SQL Server did not confirm a valid connection");
            }
        } catch (SQLException error) {
            throw SqlServerErrors.sqlError(error);
        }
    }

    public SqlServerDiscovery discover(ConnectorConfig config) {
        return SqlServerCatalog.discover(config, secretResolver);
    }

    public SqlServerReader openReader(
        ConnectorConfig config, String namespace, String table
    ) {
        return new SqlServerReader(config, secretResolver, namespace, table);
    }

    public SqlServerWriter openWriter(
        ConnectorConfig config, String namespace, String table, List<String> columns
    ) {
        return new SqlServerWriter(config, secretResolver, namespace, table, columns);
    }
}
