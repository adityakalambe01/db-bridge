package com.innodaredevil.dbbridge.engine.connector.h2;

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
import java.util.Set;

public final class H2Connector implements SqlConnector {
    private static final ConnectorCapabilities CAPABILITIES =
        new ConnectorCapabilities(true, true, true, true,
            false, false, true, true, false, true);

    @Override
    public ConnectorMetadata metadata() {
        return new ConnectorMetadata(
            "h2",
            "H2 Database",
            ConnectorFamily.SQL,
            "H2 JDBC Driver",
            "2.4.240",
            "2.4",
            new ConnectorConfig.ConfigSchema(List.of(
                new ConnectorConfig.ConfigField(
                    "mode", "Mode (mem or file)", ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField(
                    "path", "Database name or file path",
                    ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField(
                    "readOnly", "Open read-only", ConnectorConfig.FieldKind.BOOLEAN, false, false),
                new ConnectorConfig.ConfigField(
                    "allowedRoot", "Allowed root directory policy",
                    ConnectorConfig.FieldKind.STRING, false, false),
                new ConnectorConfig.ConfigField(
                    "dbCloseDelaySeconds", "In-memory close delay seconds",
                    ConnectorConfig.FieldKind.INTEGER, false, false),
                new ConnectorConfig.ConfigField(
                    "username", "Database username",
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
        H2Config.ConnectionSettings settings = H2Config.settings(config);
        try (Connection connection = H2Config.open(settings)) {
            int timeoutSeconds = Math.max(1, (int) settings.timeout().toSeconds());
            if (!connection.isValid(timeoutSeconds)) {
                throw new ConnectorException(
                    ConnectorException.ErrorCategory.CONNECTION, "H2_UNREACHABLE", true,
                    "H2 did not confirm a valid connection");
            }
        } catch (SQLException error) {
            throw H2Catalog.sqlError(error);
        }
    }

    public H2Discovery discover(ConnectorConfig config) {
        return H2Catalog.discover(config);
    }

    public H2Reader openReader(ConnectorConfig config, String schema, String table) {
        return new H2Reader(config, schema, table);
    }

    public H2Writer openWriter(
        ConnectorConfig config, String schema, String table, List<String> columns
    ) {
        return new H2Writer(config, schema, table, columns);
    }
}
