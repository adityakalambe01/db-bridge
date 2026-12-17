package com.innodaredevil.dbbridge.engine.connector.sqlite;

import com.innodaredevil.dbbridge.engine.connector.ConnectorCapabilities;
import com.innodaredevil.dbbridge.engine.connector.ConnectorCapability;
import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorFamily;
import com.innodaredevil.dbbridge.engine.connector.ConnectorMetadata;
import com.innodaredevil.dbbridge.engine.connector.SqlConnector;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class SqliteConnector implements SqlConnector {
    private static final ConnectorCapabilities CAPABILITIES =
        new ConnectorCapabilities(true, true, true, true,
            false, false, true, true, false, true);

    @Override
    public ConnectorMetadata metadata() {
        return new ConnectorMetadata(
            "sqlite",
            "SQLite",
            ConnectorFamily.SQL,
            "Xerial SQLite JDBC",
            "3.47.1.0",
            "3",
            new ConnectorConfig.ConfigSchema(List.of(
                new ConnectorConfig.ConfigField(
                    "path", "Database file path", ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField(
                    "readOnly", "Open read-only", ConnectorConfig.FieldKind.BOOLEAN, false, false),
                new ConnectorConfig.ConfigField(
                    "foreignKeys", "Enable foreign keys",
                    ConnectorConfig.FieldKind.BOOLEAN, false, false),
                new ConnectorConfig.ConfigField(
                    "busyTimeoutMs", "Busy timeout milliseconds",
                    ConnectorConfig.FieldKind.INTEGER, false, false))),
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
        SqliteConfig.ConnectionSettings settings = SqliteConfig.settings(config);
        try (Connection connection = SqliteConfig.open(settings)) {
            if (!connection.isValid((int) settings.timeout().toSeconds())) {
                throw new ConnectorException(
                    ConnectorException.ErrorCategory.CONNECTION,
                    "SQLITE_UNREACHABLE",
                    true,
                    "SQLite did not confirm a valid connection");
            }
        } catch (SQLException error) {
            throw SqliteCatalog.sqlError(error);
        }
    }

    public SqliteDiscovery discover(ConnectorConfig config) {
        return SqliteCatalog.discover(config);
    }

    public SqliteReader openReader(
        ConnectorConfig config, String namespace, String table
    ) {
        return new SqliteReader(config, namespace, table);
    }

    public SqliteWriter openWriter(
        ConnectorConfig config, String namespace, String table, List<String> columns
    ) {
        return new SqliteWriter(config, namespace, table, columns);
    }
}
