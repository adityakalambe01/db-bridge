package com.innodaredevil.dbbridge.engine.connector.sapase;

import com.innodaredevil.dbbridge.engine.connector.ConnectorCapabilities;
import com.innodaredevil.dbbridge.engine.connector.ConnectorCapability;
import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorFamily;
import com.innodaredevil.dbbridge.engine.connector.ConnectorMetadata;
import com.innodaredevil.dbbridge.engine.connector.SqlConnector;
import com.innodaredevil.dbbridge.engine.connector.sqlopen.OpenSqlJdbc;
import com.innodaredevil.dbbridge.engine.connector.sqlopen.OpenSqlSupport;
import java.util.List;
import java.util.Set;

/**
 * SAP ASE (Sybase) connector profile targeting jConnect (SAP License,
 * redistribution restricted). Fails explicitly when jConnect is absent.
 */
public final class SapAseConnector implements SqlConnector {
    public static final String ID = "sap-ase";
    public static final String PREFIX = "SAP_ASE";
    public static final String DRIVER_CLASS = "com.sybase.jdbc4.jdbc.SybDriver";
    private static final ConnectorCapabilities CAPABILITIES =
        new ConnectorCapabilities(true, false, false, false,
            false, false, false, false, false, false);

    @Override
    public ConnectorMetadata metadata() {
        return new ConnectorMetadata(
            ID, "SAP ASE", ConnectorFamily.SQL,
            "SAP jConnect (redistribution restricted)", "16.0", "0.1",
            new ConnectorConfig.ConfigSchema(List.of(
                new ConnectorConfig.ConfigField("host", "Host", ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField("port", "Port (default 5000)", ConnectorConfig.FieldKind.INTEGER, false, false),
                new ConnectorConfig.ConfigField("database", "Database", ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField("username", "Username", ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField("tls", "Enable SSL", ConnectorConfig.FieldKind.BOOLEAN, false, false))),
            CAPABILITIES);
    }

    @Override
    public Set<ConnectorCapability> implementedCapabilities() {
        return Set.of(ConnectorCapability.CONNECTION_TEST);
    }

    public String jdbcUrl(ConnectorConfig config) {
        OpenSqlSupport.requireConnectorId(config, ID);
        String host = OpenSqlSupport.requireSafeUrlToken(config.options(), ID, "host");
        int port = OpenSqlSupport.parsePort(config.options(), ID, 5000);
        String db = OpenSqlSupport.requireSafeUrlToken(config.options(), ID, "database");
        boolean tls = Boolean.parseBoolean(config.options().getOrDefault("tls", "true"));
        return "jdbc:sybase:Tds:" + host + ":" + port + "/" + db
            + "?ENABLE_SSL=" + tls;
    }

    public String boundedTopSelectSql(String schema, String table, int limit) {
        if (limit <= 0) {
            throw OpenSqlSupport.configError(ID, "limit must be positive");
        }
        String qualified = OpenSqlSupport.quoteDouble(ID, schema) + "."
            + OpenSqlSupport.quoteDouble(ID, table);
        return "SELECT TOP " + limit + " * FROM " + qualified;
    }

    public void testConnection(ConnectorConfig config) {
        ensureDriver();
        String user = OpenSqlSupport.requiredOption(config.options(), ID, "username");
        String pass = OpenSqlSupport.resolvePassword(config);
        OpenSqlJdbc.testConnection(ID, PREFIX, jdbcUrl(config), user, pass,
            (int) config.timeout().toSeconds());
    }

    private static void ensureDriver() {
        try {
            Class.forName(DRIVER_CLASS, false, SapAseConnector.class.getClassLoader());
        } catch (ClassNotFoundException error) {
            throw OpenSqlSupport.driverMissingError(ID, DRIVER_CLASS);
        }
    }
}
