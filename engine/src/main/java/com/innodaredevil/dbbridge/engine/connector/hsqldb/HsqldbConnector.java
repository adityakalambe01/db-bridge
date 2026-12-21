package com.innodaredevil.dbbridge.engine.connector.hsqldb;

import com.innodaredevil.dbbridge.engine.connector.ConnectorCapabilities;
import com.innodaredevil.dbbridge.engine.connector.ConnectorCapability;
import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorFamily;
import com.innodaredevil.dbbridge.engine.connector.ConnectorMetadata;
import com.innodaredevil.dbbridge.engine.connector.SqlConnector;
import com.innodaredevil.dbbridge.engine.connector.embedded.EmbeddedPathPolicy;
import com.innodaredevil.dbbridge.engine.connector.sqlopen.OpenSqlJdbc;
import com.innodaredevil.dbbridge.engine.connector.sqlopen.OpenSqlSupport;
import java.util.List;
import java.util.Set;

/**
 * HSQLDB connector supporting mem, file (path-policy enforced), and server modes.
 */
public final class HsqldbConnector implements SqlConnector {
    public static final String ID = "hsqldb";
    public static final String DRIVER_CLASS = "org.hsqldb.jdbc.JDBCDriver";
    private static final ConnectorCapabilities CAPABILITIES =
        new ConnectorCapabilities(true, false, false, false,
            false, false, false, false, false, false);

    @Override
    public ConnectorMetadata metadata() {
        return new ConnectorMetadata(
            ID, "HSQLDB", ConnectorFamily.SQL,
            "HSQLDB JDBC Driver", "2.7", "0.1",
            new ConnectorConfig.ConfigSchema(List.of(
                new ConnectorConfig.ConfigField("mode", "Mode (mem/file/server)", ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField("path", "Database name, path, or host/alias", ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField("allowedRoot", "Allowed root directory policy", ConnectorConfig.FieldKind.STRING, false, false),
                new ConnectorConfig.ConfigField("username", "Username", ConnectorConfig.FieldKind.STRING, false, false))),
            CAPABILITIES);
    }

    @Override
    public Set<ConnectorCapability> implementedCapabilities() {
        return Set.of(ConnectorCapability.CONNECTION_TEST);
    }

    public String jdbcUrl(ConnectorConfig config) {
        OpenSqlSupport.requireConnectorId(config, ID);
        String mode = OpenSqlSupport.requiredOption(config.options(), ID, "mode").toLowerCase();
        return switch (mode) {
            case "mem" -> "jdbc:hsqldb:mem:" + OpenSqlSupport.requireSafeUrlToken(config.options(), ID, "path");
            case "file" -> "jdbc:hsqldb:file:" + EmbeddedPathPolicy.resolveAllowedPath(ID, config);
            case "server" -> "jdbc:hsqldb:hsql://" + OpenSqlSupport.requireSafeUrlToken(config.options(), ID, "path");
            default -> throw OpenSqlSupport.configError(ID, "HSQLDB mode must be mem, file, or server");
        };
    }

    public void testConnection(ConnectorConfig config) {
        EmbeddedPathPolicy.ensureDriverPresent(ID, DRIVER_CLASS, getClass().getClassLoader());
        String user = config.options().getOrDefault("username", "SA");
        String pass = OpenSqlSupport.resolvePassword(config);
        OpenSqlJdbc.testConnection(ID, "HSQLDB", jdbcUrl(config), user, pass, (int) config.timeout().toSeconds());
    }
}
