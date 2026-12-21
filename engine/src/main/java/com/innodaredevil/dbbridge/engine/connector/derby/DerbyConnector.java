package com.innodaredevil.dbbridge.engine.connector.derby;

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
 * Apache Derby connector supporting embedded (path-policy enforced) and network modes.
 */
public final class DerbyConnector implements SqlConnector {
    public static final String ID = "derby";
    public static final String EMBEDDED_DRIVER = "org.apache.derby.jdbc.EmbeddedDriver";
    public static final String NETWORK_DRIVER = "org.apache.derby.jdbc.ClientDriver";
    private static final ConnectorCapabilities CAPABILITIES =
        new ConnectorCapabilities(true, false, false, false,
            false, false, false, false, false, false);

    @Override
    public ConnectorMetadata metadata() {
        return new ConnectorMetadata(
            ID, "Apache Derby", ConnectorFamily.SQL,
            "Apache Derby JDBC Driver", "10.17", "0.1",
            new ConnectorConfig.ConfigSchema(List.of(
                new ConnectorConfig.ConfigField("mode", "Mode (embedded/network)", ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField("path", "Database path or host:port/db", ConnectorConfig.FieldKind.STRING, true, false),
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
            case "embedded" -> "jdbc:derby:" + EmbeddedPathPolicy.resolveAllowedPath(ID, config);
            case "network" -> "jdbc:derby://" + OpenSqlSupport.requireSafeUrlToken(config.options(), ID, "path");
            default -> throw OpenSqlSupport.configError(ID, "Derby mode must be embedded or network");
        };
    }

    public void testConnection(ConnectorConfig config) {
        String mode = OpenSqlSupport.requiredOption(config.options(), ID, "mode").toLowerCase();
        String driver = "network".equals(mode) ? NETWORK_DRIVER : EMBEDDED_DRIVER;
        EmbeddedPathPolicy.ensureDriverPresent(ID, driver, getClass().getClassLoader());
        String user = config.options().getOrDefault("username", "");
        String pass = OpenSqlSupport.resolvePassword(config);
        OpenSqlJdbc.testConnection(ID, "DERBY", jdbcUrl(config), user, pass, (int) config.timeout().toSeconds());
    }
}
