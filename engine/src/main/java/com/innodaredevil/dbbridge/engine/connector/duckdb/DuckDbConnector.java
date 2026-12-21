package com.innodaredevil.dbbridge.engine.connector.duckdb;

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
 * DuckDB embedded OLAP connector supporting mem and file (path-policy enforced) modes.
 * Single-writer file-lock semantics apply.
 */
public final class DuckDbConnector implements SqlConnector {
    public static final String ID = "duckdb";
    public static final String DRIVER_CLASS = "org.duckdb.DuckDBDriver";
    private static final ConnectorCapabilities CAPABILITIES =
        new ConnectorCapabilities(true, false, false, false,
            false, false, false, false, false, false);

    @Override
    public ConnectorMetadata metadata() {
        return new ConnectorMetadata(
            ID, "DuckDB", ConnectorFamily.SQL,
            "duckdb-jdbc", "1.1", "0.1",
            new ConnectorConfig.ConfigSchema(List.of(
                new ConnectorConfig.ConfigField("mode", "Mode (mem/file)", ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField("path", "Database file path (or :memory:)", ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField("allowedRoot", "Allowed root directory policy", ConnectorConfig.FieldKind.STRING, false, false))),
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
            case "mem" -> "jdbc:duckdb:";
            case "file" -> "jdbc:duckdb:" + EmbeddedPathPolicy.resolveAllowedPath(ID, config);
            default -> throw OpenSqlSupport.configError(ID, "DuckDB mode must be mem or file");
        };
    }

    public void testConnection(ConnectorConfig config) {
        EmbeddedPathPolicy.ensureDriverPresent(ID, DRIVER_CLASS, getClass().getClassLoader());
        OpenSqlJdbc.testConnection(ID, "DUCKDB", jdbcUrl(config), "", "", (int) config.timeout().toSeconds());
    }
}
