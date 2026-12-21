package com.innodaredevil.dbbridge.engine.connector.firebird;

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
 * Firebird SQL connector profile targeting the Jaybird JDBC driver
 * (org.firebirdsql.jdbc.FBDriver). Fails explicitly if Jaybird is absent.
 */
public final class FirebirdConnector implements SqlConnector {
    public static final String ID = "firebird";
    public static final String PREFIX = "FIREBIRD";
    public static final String DRIVER_CLASS = "org.firebirdsql.jdbc.FBDriver";
    private static final ConnectorCapabilities CAPABILITIES =
        new ConnectorCapabilities(true, true, false, false,
            false, false, false, false, false, false);

    @Override
    public ConnectorMetadata metadata() {
        return new ConnectorMetadata(
            ID, "Firebird", ConnectorFamily.SQL,
            "Jaybird JDBC Driver", "5.0", "0.1",
            new ConnectorConfig.ConfigSchema(List.of(
                new ConnectorConfig.ConfigField("host", "Host", ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField("port", "Port (default 3050)", ConnectorConfig.FieldKind.INTEGER, false, false),
                new ConnectorConfig.ConfigField("database", "Database alias or path", ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField("username", "Username", ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField("charset", "Encoding (default UTF8)", ConnectorConfig.FieldKind.STRING, false, false))),
            CAPABILITIES);
    }

    @Override
    public Set<ConnectorCapability> implementedCapabilities() {
        return Set.of(
            ConnectorCapability.CONNECTION_TEST,
            ConnectorCapability.DISCOVERY);
    }

    public String jdbcUrl(ConnectorConfig config) {
        OpenSqlSupport.requireConnectorId(config, ID);
        String host = OpenSqlSupport.requireSafeUrlToken(config.options(), ID, "host");
        int port = OpenSqlSupport.parsePort(config.options(), ID, 3050);
        String db = OpenSqlSupport.requireSafeUrlToken(config.options(), ID, "database");
        String charset = config.options().getOrDefault("charset", "UTF8").trim();
        if (!charset.matches("[A-Za-z0-9_]{1,32}")) {
            throw OpenSqlSupport.configError(ID, "Invalid Firebird charset");
        }
        return "jdbc:firebirdsql://" + host + ":" + port + "/" + db + "?encoding=" + charset;
    }

    public String pagedSelectSql(String table, int limit, int offset) {
        if (limit <= 0 || offset < 0) {
            throw OpenSqlSupport.configError(ID, "limit must be positive and offset non-negative");
        }
        return "SELECT * FROM " + OpenSqlSupport.quoteDouble(ID, table)
            + " OFFSET " + offset + " ROWS FETCH NEXT " + limit + " ROWS ONLY";
    }

    public void testConnection(ConnectorConfig config) {
        ensureJaybirdPresent();
        String user = OpenSqlSupport.requiredOption(config.options(), ID, "username");
        String pass = OpenSqlSupport.resolvePassword(config);
        OpenSqlJdbc.testConnection(ID, PREFIX, jdbcUrl(config), user, pass,
            (int) config.timeout().toSeconds());
    }

    public OpenSqlJdbc.DiscoveryResult discover(ConnectorConfig config) {
        ensureJaybirdPresent();
        String user = OpenSqlSupport.requiredOption(config.options(), ID, "username");
        String pass = OpenSqlSupport.resolvePassword(config);
        return OpenSqlJdbc.discover(ID, PREFIX, jdbcUrl(config), user, pass);
    }

    private static void ensureJaybirdPresent() {
        try {
            Class.forName(DRIVER_CLASS, false, FirebirdConnector.class.getClassLoader());
        } catch (ClassNotFoundException error) {
            throw OpenSqlSupport.driverMissingError(ID, DRIVER_CLASS);
        }
    }
}
