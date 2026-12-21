package com.innodaredevil.dbbridge.engine.connector.db2;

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
 * IBM Db2 connector profile targeting the licensed IBM JCC driver.
 * Fails explicitly when com.ibm.db2.jcc.DB2Driver is absent.
 */
public final class Db2Connector implements SqlConnector {
    public static final String ID = "db2";
    public static final String PREFIX = "DB2";
    public static final String DRIVER_CLASS = "com.ibm.db2.jcc.DB2Driver";
    private static final ConnectorCapabilities CAPABILITIES =
        new ConnectorCapabilities(true, false, false, false,
            false, false, false, false, false, false);

    @Override
    public ConnectorMetadata metadata() {
        return new ConnectorMetadata(
            ID, "IBM Db2", ConnectorFamily.SQL,
            "IBM JCC Driver (IBM License)", "11.5", "0.1",
            new ConnectorConfig.ConfigSchema(List.of(
                new ConnectorConfig.ConfigField("host", "Host", ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField("port", "Port (default 50000)", ConnectorConfig.FieldKind.INTEGER, false, false),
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
        int port = OpenSqlSupport.parsePort(config.options(), ID, 50000);
        String db = OpenSqlSupport.requireSafeUrlToken(config.options(), ID, "database");
        boolean tls = Boolean.parseBoolean(config.options().getOrDefault("tls", "true"));
        return "jdbc:db2://" + host + ":" + port + "/" + db
            + ":sslConnection=" + tls + ";";
    }

    public String pagedSelectSql(String schema, String table, int limit, int offset) {
        if (limit <= 0 || offset < 0) {
            throw OpenSqlSupport.configError(ID, "limit must be positive and offset non-negative");
        }
        String qualified = OpenSqlSupport.quoteDouble(ID, schema) + "."
            + OpenSqlSupport.quoteDouble(ID, table);
        return "SELECT * FROM " + qualified
            + " OFFSET " + offset + " ROWS FETCH NEXT " + limit + " ROWS ONLY";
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
            Class.forName(DRIVER_CLASS, false, Db2Connector.class.getClassLoader());
        } catch (ClassNotFoundException error) {
            throw OpenSqlSupport.driverMissingError(ID, DRIVER_CLASS);
        }
    }
}
