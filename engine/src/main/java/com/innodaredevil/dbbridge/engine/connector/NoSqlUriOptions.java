package com.innodaredevil.dbbridge.engine.connector;

import java.net.URI;
import java.util.Map;

final class NoSqlUriOptions {
    private NoSqlUriOptions() {}

    static boolean apply(
        String connectorId, String scheme, URI parsed, Map<String, String> options
    ) {
        String lower = scheme.toLowerCase(java.util.Locale.ROOT);
        switch (connectorId) {
            case "redis" -> {
                String db = options.remove("database");
                options.put("database", db == null || db.isBlank() ? "0" : db);
                if ("rediss".equals(lower)) options.put("tlsMode", "REQUIRED");
                return true;
            }
            case "cassandra" -> {
                options.put("contactPoints", options.remove("host"));
                String ks = options.remove("database");
                if (ks != null && !ks.isBlank()) options.put("keyspace", ks);
                return true;
            }
            case "couchdb" -> {
                if ("couchdbs".equals(lower)) options.put("tlsMode", "REQUIRED");
                return true;
            }
            case "dynamodb" -> {
                options.remove("host");
                options.remove("port");
                String table = options.remove("database");
                if (table != null && !table.isBlank()) options.put("table", table);
                if (!options.containsKey("region") && parsed.getHost() != null) {
                    options.put("region", parsed.getHost());
                }
                return true;
            }
            case "couchbase" -> {
                String bucket = options.remove("database");
                if (bucket != null && !bucket.isBlank()) options.put("bucket", bucket);
                String host = options.remove("host");
                String port = options.remove("port");
                String connStr = lower + "://" + host
                    + (port == null || port.isBlank() ? "" : ":" + port);
                options.put("connectionString", connStr);
                if ("couchbases".equals(lower)) options.put("tlsMode", "REQUIRED");
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    static boolean isPinnedTlsIncompatible(ConnectorConfig config) {
        String id = config.connectorId();
        String tlsMode = config.options().getOrDefault("tlsMode", "")
            .trim().toUpperCase(java.util.Locale.ROOT);
        return switch (id) {
            case "redis", "couchdb", "cassandra", "couchbase" -> "REQUIRED".equals(tlsMode);
            default -> false;
        };
    }
}
