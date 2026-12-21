package com.innodaredevil.dbbridge.engine.connector.oracle;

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
 * Oracle Database connector profile targeting licensed ojdbc drivers.
 * Fails explicitly when ojdbc is not supplied on the classpath.
 */
public final class OracleConnector implements SqlConnector {
    public static final String ID = "oracle";
    public static final String PREFIX = "ORACLE";
    public static final String DRIVER_CLASS = "oracle.jdbc.OracleDriver";
    private static final ConnectorCapabilities CAPABILITIES =
        new ConnectorCapabilities(true, false, false, false,
            false, false, false, false, false, false);

    @Override
    public ConnectorMetadata metadata() {
        return new ConnectorMetadata(
            ID, "Oracle Database", ConnectorFamily.SQL,
            "Oracle JDBC (ojdbc, Oracle Free Use)", "23.5", "0.1",
            new ConnectorConfig.ConfigSchema(List.of(
                new ConnectorConfig.ConfigField("host", "Host", ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField("port", "Port (default 1521)", ConnectorConfig.FieldKind.INTEGER, false, false),
                new ConnectorConfig.ConfigField("serviceName", "Service name", ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField("username", "Username", ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField("tls", "Enable TCPS/TLS", ConnectorConfig.FieldKind.BOOLEAN, false, false),
                new ConnectorConfig.ConfigField("numberPrecisionPolicy", "NUMBER policy (strict/decimal/string)", ConnectorConfig.FieldKind.STRING, false, false))),
            CAPABILITIES);
    }

    @Override
    public Set<ConnectorCapability> implementedCapabilities() {
        return Set.of(ConnectorCapability.CONNECTION_TEST);
    }

    public String jdbcUrl(ConnectorConfig config) {
        OpenSqlSupport.requireConnectorId(config, ID);
        String host = OpenSqlSupport.requireSafeUrlToken(config.options(), ID, "host");
        int port = OpenSqlSupport.parsePort(config.options(), ID, 1521);
        String service = OpenSqlSupport.requireSafeUrlToken(config.options(), ID, "serviceName");
        String policy = config.options().getOrDefault("numberPrecisionPolicy", "strict").trim();
        if (!Set.of("strict", "decimal", "string").contains(policy)) {
            throw OpenSqlSupport.configError(ID, "Unsupported numberPrecisionPolicy: " + policy);
        }
        boolean tls = Boolean.parseBoolean(config.options().getOrDefault("tls", "true"));
        String protocol = tls ? "tcps" : "tcp";
        return "jdbc:oracle:thin:@(DESCRIPTION=(ADDRESS=(PROTOCOL=" + protocol
            + ")(HOST=" + host + ")(PORT=" + port
            + "))(CONNECT_DATA=(SERVICE_NAME=" + service + ")))";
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
            Class.forName(DRIVER_CLASS, false, OracleConnector.class.getClassLoader());
        } catch (ClassNotFoundException error) {
            throw OpenSqlSupport.driverMissingError(ID, DRIVER_CLASS);
        }
    }
}
