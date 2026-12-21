package com.innodaredevil.dbbridge.engine.connector.cockroachdb;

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
 * CockroachDB connector using pgJDBC wire transport with a Cockroach-specific
 * capability profile. PostgreSQL wire compatibility never grants inherited
 * DDL, checkpoint, or retry behavior.
 */
public final class CockroachDbConnector implements SqlConnector {
    public static final String ID = "cockroachdb";
    public static final String PREFIX = "CRDB";
    private static final ConnectorCapabilities CAPABILITIES =
        new ConnectorCapabilities(true, true, false, false,
            false, false, false, false, false, false);

    @Override
    public ConnectorMetadata metadata() {
        return new ConnectorMetadata(
            ID, "CockroachDB", ConnectorFamily.SQL,
            "pgJDBC (CockroachDB profile)", "42.7.8", "0.1",
            new ConnectorConfig.ConfigSchema(List.of(
                new ConnectorConfig.ConfigField("host", "Host", ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField("port", "Port (default 26257)", ConnectorConfig.FieldKind.INTEGER, false, false),
                new ConnectorConfig.ConfigField("database", "Database", ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField("username", "Username", ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField("sslMode", "SSL mode (disable/require/verify-full)", ConnectorConfig.FieldKind.STRING, false, false))),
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
        int port = OpenSqlSupport.parsePort(config.options(), ID, 26257);
        String db = OpenSqlSupport.requireSafeUrlToken(config.options(), ID, "database");
        String ssl = config.options().getOrDefault("sslMode", "require").trim();
        if (!Set.of("disable", "require", "verify-ca", "verify-full").contains(ssl)) {
            throw OpenSqlSupport.configError(ID, "Unsupported sslMode: " + ssl);
        }
        return "jdbc:postgresql://" + host + ":" + port + "/" + db
            + "?sslmode=" + ssl + "&ApplicationName=db-bridge-cockroachdb";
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
