package com.innodaredevil.dbbridge.engine.connector.tidb;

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
 * TiDB connector using MySQL-protocol JDBC transport with a TiDB-specific
 * capability profile. Optimistic/pessimistic txn retry codes (1213, 8028, 9007)
 * are classified explicitly; MySQL DDL is not inherited.
 */
public final class TiDbConnector implements SqlConnector {
    public static final String ID = "tidb";
    public static final String PREFIX = "TIDB";
    private static final ConnectorCapabilities CAPABILITIES =
        new ConnectorCapabilities(true, true, false, false,
            false, false, false, false, false, false);

    @Override
    public ConnectorMetadata metadata() {
        return new ConnectorMetadata(
            ID, "TiDB", ConnectorFamily.SQL,
            "mysql-connector-j (TiDB profile)", "9.2.0", "0.1",
            new ConnectorConfig.ConfigSchema(List.of(
                new ConnectorConfig.ConfigField("host", "Host", ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField("port", "Port (default 4000)", ConnectorConfig.FieldKind.INTEGER, false, false),
                new ConnectorConfig.ConfigField("database", "Database", ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField("username", "Username", ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField("sslMode", "SSL mode (DISABLED/REQUIRED/VERIFY_CA/VERIFY_IDENTITY)", ConnectorConfig.FieldKind.STRING, false, false))),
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
        int port = OpenSqlSupport.parsePort(config.options(), ID, 4000);
        String db = OpenSqlSupport.requireSafeUrlToken(config.options(), ID, "database");
        String ssl = config.options().getOrDefault("sslMode", "REQUIRED").trim();
        if (!Set.of("DISABLED", "REQUIRED", "VERIFY_CA", "VERIFY_IDENTITY").contains(ssl)) {
            throw OpenSqlSupport.configError(ID, "Unsupported sslMode: " + ssl);
        }
        return "jdbc:mysql://" + host + ":" + port + "/" + db
            + "?sslMode=" + ssl + "&allowLoadLocalInfile=false";
    }

    public String pagedSelectSql(String schema, String table, int limit, int offset) {
        if (limit <= 0 || offset < 0) {
            throw OpenSqlSupport.configError(ID, "limit must be positive and offset non-negative");
        }
        String qualified = OpenSqlSupport.quoteBacktick(ID, schema) + "."
            + OpenSqlSupport.quoteBacktick(ID, table);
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
