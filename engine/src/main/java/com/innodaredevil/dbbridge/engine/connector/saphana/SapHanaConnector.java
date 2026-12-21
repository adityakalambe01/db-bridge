package com.innodaredevil.dbbridge.engine.connector.saphana;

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
 * SAP HANA connector profile targeting ngdbc (SAP License, redistribution
 * restricted). Fails explicitly when ngdbc is absent from the classpath.
 */
public final class SapHanaConnector implements SqlConnector {
    public static final String ID = "sap-hana";
    public static final String PREFIX = "SAP_HANA";
    public static final String DRIVER_CLASS = "com.sap.db.jdbc.Driver";
    private static final ConnectorCapabilities CAPABILITIES =
        new ConnectorCapabilities(true, false, false, false,
            false, false, false, false, false, false);

    @Override
    public ConnectorMetadata metadata() {
        return new ConnectorMetadata(
            ID, "SAP HANA", ConnectorFamily.SQL,
            "SAP HANA JDBC (ngdbc, redistribution restricted)", "2.20", "0.1",
            new ConnectorConfig.ConfigSchema(List.of(
                new ConnectorConfig.ConfigField("host", "Host", ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField("port", "Port (default 30015)", ConnectorConfig.FieldKind.INTEGER, false, false),
                new ConnectorConfig.ConfigField("database", "Tenant database", ConnectorConfig.FieldKind.STRING, false, false),
                new ConnectorConfig.ConfigField("username", "Username", ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField("tls", "Encrypt connection", ConnectorConfig.FieldKind.BOOLEAN, false, false))),
            CAPABILITIES);
    }

    @Override
    public Set<ConnectorCapability> implementedCapabilities() {
        return Set.of(ConnectorCapability.CONNECTION_TEST);
    }

    public String jdbcUrl(ConnectorConfig config) {
        OpenSqlSupport.requireConnectorId(config, ID);
        String host = OpenSqlSupport.requireSafeUrlToken(config.options(), ID, "host");
        int port = OpenSqlSupport.parsePort(config.options(), ID, 30015);
        boolean tls = Boolean.parseBoolean(config.options().getOrDefault("tls", "true"));
        String db = config.options().get("database");
        String suffix = (db == null || db.isBlank())
            ? "" : "&databaseName=" + OpenSqlSupport.requireSafeUrlToken(config.options(), ID, "database");
        return "jdbc:sap://" + host + ":" + port + "?encrypt=" + tls + suffix;
    }

    public String pagedSelectSql(String schema, String table, int limit, int offset) {
        if (limit <= 0 || offset < 0) {
            throw OpenSqlSupport.configError(ID, "limit must be positive and offset non-negative");
        }
        String qualified = OpenSqlSupport.quoteDouble(ID, schema) + "."
            + OpenSqlSupport.quoteDouble(ID, table);
        return "SELECT * FROM " + qualified + " LIMIT " + limit + " OFFSET " + offset;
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
            Class.forName(DRIVER_CLASS, false, SapHanaConnector.class.getClassLoader());
        } catch (ClassNotFoundException error) {
            throw OpenSqlSupport.driverMissingError(ID, DRIVER_CLASS);
        }
    }
}
