package com.innodaredevil.dbbridge.engine.connector.yugabytedb;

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
 * YugabyteDB YSQL connector. YCQL belongs to the NoSQL/wide-column track and
 * is explicitly rejected here so the two APIs are never conflated.
 */
public final class YugabyteYsqlConnector implements SqlConnector {
    public static final String ID = "yugabytedb";
    public static final String PREFIX = "YB_YSQL";
    private static final ConnectorCapabilities CAPABILITIES =
        new ConnectorCapabilities(true, true, false, false,
            false, false, false, false, false, false);

    @Override
    public ConnectorMetadata metadata() {
        return new ConnectorMetadata(
            ID, "YugabyteDB (YSQL)", ConnectorFamily.SQL,
            "pgJDBC (YSQL profile)", "42.7.8", "0.1",
            new ConnectorConfig.ConfigSchema(List.of(
                new ConnectorConfig.ConfigField("host", "Host", ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField("port", "Port (default 5433)", ConnectorConfig.FieldKind.INTEGER, false, false),
                new ConnectorConfig.ConfigField("database", "Database", ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField("username", "Username", ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField("api", "API (must be ysql)", ConnectorConfig.FieldKind.STRING, false, false),
                new ConnectorConfig.ConfigField("sslMode", "SSL mode", ConnectorConfig.FieldKind.STRING, false, false))),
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
        String api = config.options().getOrDefault("api", "ysql").trim().toLowerCase();
        if (!"ysql".equals(api)) {
            throw OpenSqlSupport.configError(
                ID, "YugabyteDB SQL connector supports 'ysql' only; YCQL belongs to the wide-column NoSQL track");
        }
        String host = OpenSqlSupport.requireSafeUrlToken(config.options(), ID, "host");
        int port = OpenSqlSupport.parsePort(config.options(), ID, 5433);
        String db = OpenSqlSupport.requireSafeUrlToken(config.options(), ID, "database");
        String ssl = config.options().getOrDefault("sslMode", "require").trim();
        if (!Set.of("disable", "require", "verify-ca", "verify-full").contains(ssl)) {
            throw OpenSqlSupport.configError(ID, "Unsupported sslMode: " + ssl);
        }
        return "jdbc:postgresql://" + host + ":" + port + "/" + db
            + "?sslmode=" + ssl + "&ApplicationName=db-bridge-yugabyte-ysql";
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
        String user = OpenSqlSupport.requiredOption(config.options(), ID, "username");
        String pass = OpenSqlSupport.resolvePassword(config);
        OpenSqlJdbc.testConnection(ID, PREFIX, jdbcUrl(config), user, pass,
            (int) config.timeout().toSeconds());
    }

    public OpenSqlJdbc.DiscoveryResult discover(ConnectorConfig config) {
        String user = OpenSqlSupport.requiredOption(config.options(), ID, "username");
        String pass = OpenSqlSupport.resolvePassword(config);
        return OpenSqlJdbc.discover(ID, PREFIX, jdbcUrl(config), user, pass);
    }
}
