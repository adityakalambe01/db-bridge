package com.innodaredevil.dbbridge.engine.connector.oceanbase;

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
 * OceanBase connector requiring an explicit tenant compatibility mode ('mysql'
 * or 'oracle'). Support is never inferred from MySQL wire compatibility.
 */
public final class OceanBaseConnector implements SqlConnector {
    public static final String ID = "oceanbase";
    public static final String PREFIX = "OCEANBASE";
    private static final ConnectorCapabilities CAPABILITIES =
        new ConnectorCapabilities(true, true, false, false,
            false, false, false, false, false, false);

    @Override
    public ConnectorMetadata metadata() {
        return new ConnectorMetadata(
            ID, "OceanBase", ConnectorFamily.SQL,
            "OceanBase / MySQL-mode JDBC", "2.4", "0.1",
            new ConnectorConfig.ConfigSchema(List.of(
                new ConnectorConfig.ConfigField("host", "Host", ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField("port", "Port (default 2881)", ConnectorConfig.FieldKind.INTEGER, false, false),
                new ConnectorConfig.ConfigField("database", "Database / Schema", ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField("username", "Username (user@tenant)", ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField("mode", "Compatibility mode (mysql or oracle)", ConnectorConfig.FieldKind.STRING, true, false))),
            CAPABILITIES);
    }

    @Override
    public Set<ConnectorCapability> implementedCapabilities() {
        return Set.of(
            ConnectorCapability.CONNECTION_TEST,
            ConnectorCapability.DISCOVERY);
    }

    public String requireMode(ConnectorConfig config) {
        OpenSqlSupport.requireConnectorId(config, ID);
        String mode = OpenSqlSupport.requiredOption(config.options(), ID, "mode").toLowerCase();
        if (!"mysql".equals(mode) && !"oracle".equals(mode)) {
            throw OpenSqlSupport.configError(ID, "OceanBase 'mode' must be explicitly 'mysql' or 'oracle'");
        }
        return mode;
    }

    public String jdbcUrl(ConnectorConfig config) {
        String mode = requireMode(config);
        String host = OpenSqlSupport.requireSafeUrlToken(config.options(), ID, "host");
        int port = OpenSqlSupport.parsePort(config.options(), ID, 2881);
        String db = OpenSqlSupport.requireSafeUrlToken(config.options(), ID, "database");
        if ("oracle".equals(mode)) {
            return "jdbc:oceanbase://" + host + ":" + port + "/" + db;
        }
        return "jdbc:mysql://" + host + ":" + port + "/" + db
            + "?allowLoadLocalInfile=false";
    }

    public String pagedSelectSql(String mode, String schema, String table, int limit, int offset) {
        if (limit <= 0 || offset < 0) {
            throw OpenSqlSupport.configError(ID, "limit must be positive and offset non-negative");
        }
        if ("oracle".equalsIgnoreCase(mode)) {
            String qualified = OpenSqlSupport.quoteDouble(ID, schema) + "."
                + OpenSqlSupport.quoteDouble(ID, table);
            return "SELECT * FROM " + qualified
                + " OFFSET " + offset + " ROWS FETCH NEXT " + limit + " ROWS ONLY";
        }
        if ("mysql".equalsIgnoreCase(mode)) {
            String qualified = OpenSqlSupport.quoteBacktick(ID, schema) + "."
                + OpenSqlSupport.quoteBacktick(ID, table);
            return "SELECT * FROM " + qualified + " LIMIT " + limit + " OFFSET " + offset;
        }
        throw OpenSqlSupport.configError(ID, "OceanBase 'mode' must be 'mysql' or 'oracle'");
    }

    public void testConnection(ConnectorConfig config) {
        String mode = requireMode(config);
        if ("oracle".equals(mode) && !isDriverPresent("com.oceanbase.jdbc.Driver")) {
            throw OpenSqlSupport.driverMissingError(ID, "com.oceanbase.jdbc.Driver");
        }
        String user = OpenSqlSupport.requiredOption(config.options(), ID, "username");
        String pass = OpenSqlSupport.resolvePassword(config);
        OpenSqlJdbc.testConnection(ID, PREFIX, jdbcUrl(config), user, pass,
            (int) config.timeout().toSeconds());
    }

    public OpenSqlJdbc.DiscoveryResult discover(ConnectorConfig config) {
        String mode = requireMode(config);
        if ("oracle".equals(mode) && !isDriverPresent("com.oceanbase.jdbc.Driver")) {
            throw OpenSqlSupport.driverMissingError(ID, "com.oceanbase.jdbc.Driver");
        }
        String user = OpenSqlSupport.requiredOption(config.options(), ID, "username");
        String pass = OpenSqlSupport.resolvePassword(config);
        return OpenSqlJdbc.discover(ID, PREFIX, jdbcUrl(config), user, pass);
    }

    private static boolean isDriverPresent(String className) {
        try {
            Class.forName(className, false, OceanBaseConnector.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException error) {
            return false;
        }
    }
}
