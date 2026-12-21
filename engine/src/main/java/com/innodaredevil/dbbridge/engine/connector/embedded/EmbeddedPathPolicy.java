package com.innodaredevil.dbbridge.engine.connector.embedded;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.sqlopen.OpenSqlSupport;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;

/**
 * Enforces deployment path-policy boundaries for embedded database files
 * (HSQLDB, Apache Derby, DuckDB) so local file access stays confined to an
 * operator-configured root directory.
 */
public final class EmbeddedPathPolicy {
    private EmbeddedPathPolicy() {}

    public static Path resolveAllowedPath(String providerId, ConnectorConfig config) {
        String raw = OpenSqlSupport.requiredOption(config.options(), providerId, "path");
        if (raw.indexOf('\0') >= 0 || raw.contains(";") || raw.contains("://")) {
            throw OpenSqlSupport.configError(providerId, "Embedded path must not contain URL parameters");
        }
        Path target;
        try {
            target = Path.of(raw).toAbsolutePath().normalize();
        } catch (InvalidPathException error) {
            throw OpenSqlSupport.configError(providerId, "Embedded database path is invalid");
        }
        String allowedRoot = config.options().get("allowedRoot");
        if (allowedRoot != null && !allowedRoot.isBlank()) {
            Path root;
            try {
                root = Path.of(allowedRoot).toAbsolutePath().normalize();
            } catch (InvalidPathException error) {
                throw OpenSqlSupport.configError(providerId, "allowedRoot path is invalid");
            }
            if (!target.startsWith(root)) {
                throw OpenSqlSupport.configError(providerId, "Database path is outside allowedRoot policy");
            }
        }
        return target;
    }

    public static void ensureDriverPresent(String providerId, String driverClass, ClassLoader loader) {
        try {
            Class.forName(driverClass, false, loader);
        } catch (ClassNotFoundException error) {
            throw OpenSqlSupport.driverMissingError(providerId, driverClass);
        }
    }
}
