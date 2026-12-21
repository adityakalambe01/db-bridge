package com.innodaredevil.dbbridge.engine.connector;

import java.net.URI;
import java.net.URISyntaxException;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.List;

public final class ConnectionConfigNormalizer {
    private ConnectionConfigNormalizer() {
    }

    public static ConnectorConfig fromUri(
        String uri,
        String secretReference,
        Duration timeout
    ) {
        if (uri == null || uri.isBlank()) {
            throw new IllegalArgumentException("Connection URI is required");
        }
        final URI parsed;
        try {
            parsed = new URI(uri.trim());
        } catch (URISyntaxException error) {
            throw new IllegalArgumentException("Malformed connection URI");
        }
        String scheme = parsed.getScheme();
        if (scheme == null) {
            throw new IllegalArgumentException("Connection URI scheme is required");
        }
        String connectorId = normalizeScheme(scheme);
        validateRemoteDestination(connectorId, parsed);
        Map<String, String> options = new LinkedHashMap<>();
        if (!"sqlite".equals(connectorId)) {
            options.put("host", parsed.getHost());
            options.put("port", port(parsed, connectorId));
            String database = parsed.getPath() == null ? "" : parsed.getPath().replaceFirst("^/", "");
            options.put("database", decode(database));
            String userInfo = parsed.getRawUserInfo();
            if (userInfo != null) {
                String decodedUserInfo = decode(userInfo);
                if (decodedUserInfo.contains(":")) {
                    throw new IllegalArgumentException(
                        "URI passwords must be supplied as a write-only secret reference");
                }
            }
            if (userInfo != null && userInfo.contains(":")) {
                throw new IllegalArgumentException(
                    "URI passwords must be supplied as a write-only secret reference");
            }
            if (userInfo != null) {
                options.put("username", decode(userInfo));
            }
            parseQuery(options, parsed);
            NoSqlUriOptions.apply(connectorId, scheme, parsed, options);
        } else {
            options.put("path", decode(parsed.getPath()));
            parseQuery(options, parsed);
        }
        return new ConnectorConfig(
            connectorId,
            Map.copyOf(options),
            secretReference == null ? null : new ConnectorConfig.SecretReference(secretReference),
            timeout == null ? Duration.ofSeconds(10) : timeout);
    }

    public static String normalizeScheme(String scheme) {
        return switch (scheme.toLowerCase(Locale.ROOT)) {
            case "postgresql", "postgres" -> "postgresql";
            case "mysql" -> "mysql";
            case "mariadb" -> "mariadb";
            case "sqlserver", "mssql" -> "sqlserver";
            case "mongodb" -> "mongodb";
            case "redis", "rediss" -> "redis";
            case "cassandra" -> "cassandra";
            case "couchdb", "couchdbs" -> "couchdb";
            case "dynamodb" -> "dynamodb";
            case "couchbase", "couchbases" -> "couchbase";
            case "mongodb+srv" -> throw new IllegalArgumentException(
                "MongoDB SRV URIs are not supported; use a mongodb URI");
            case "sqlite", "sqlite3" -> "sqlite";
            default -> throw new IllegalArgumentException(
                "Unsupported connection URI scheme: " + scheme);
        };
    }

    public static void validateRemoteDestination(String connectorId, URI uri) {
        if ("sqlite".equals(connectorId) || "dynamodb".equals(connectorId)) {
            return;
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("Connection URI host is required");
        }
        validateHost(connectorId, host);
    }

    public static void validateHost(String connectorId, String host) {
        validateHost(connectorId, host, DEFAULT_HOST_RESOLVER);
    }

    public static void setDestinationAllowlist(String allowlist) {
        DestinationPolicy.setAllowlist(allowlist);
    }

    public static ConnectorConfig validateConfig(ConnectorConfig config) {
        return validateConfig(config, DEFAULT_HOST_RESOLVER);
    }

    public static ConnectorConfig validateConfig(
        ConnectorConfig config,
        HostResolver resolver
    ) {
        if (config == null) {
            throw new IllegalArgumentException("Connector config is required");
        }
        if ("sqlite".equals(config.connectorId())) {
            return config;
        }
        String host = config.options().get("host");
        String sslMode = config.options().getOrDefault(
            "sslmode",
            config.options().getOrDefault("sslMode", ""));
        if (sslMode.toLowerCase(Locale.ROOT).contains("verify")
            || sslMode.equalsIgnoreCase("VERIFY_IDENTITY")) {
            throw new IllegalArgumentException(
                "Pinned destination is incompatible with hostname-verifying TLS");
        }
        String tlsMode = config.options().getOrDefault("tlsMode", "");
        if (tlsMode.toUpperCase(Locale.ROOT).contains("VERIFY")
            || NoSqlUriOptions.isPinnedTlsIncompatible(config)) {
            throw new IllegalArgumentException(
                "Pinned destination is incompatible with hostname-verifying TLS");
        }
        if ("sqlserver".equals(config.connectorId())) {
            String encrypt = config.options().getOrDefault("encrypt", "true")
                .trim().toLowerCase(Locale.ROOT);
            boolean trustCert = "true".equalsIgnoreCase(
                config.options().getOrDefault("trustServerCertificate", "false").trim());
            if (("true".equals(encrypt) || "strict".equals(encrypt)) && !trustCert) {
                throw new IllegalArgumentException(
                    "Pinned destination is incompatible with hostname-verifying TLS");
            }
        }
        if ("mariadb".equals(config.connectorId())) {
            String mariaSsl = config.options().getOrDefault("sslMode", "verify-full")
                .trim().toLowerCase(Locale.ROOT);
            if ("verify-full".equals(mariaSsl)) {
                throw new IllegalArgumentException(
                    "Pinned destination is incompatible with hostname-verifying TLS");
            }
        }
        String pinnedAddress = DestinationPolicy.resolveAndPin(
            config.connectorId(), host, resolver);
        if (pinnedAddress == null || pinnedAddress.isBlank()) {
            return config;
        }
        java.util.LinkedHashMap<String, String> pinnedOptions =
            new java.util.LinkedHashMap<>(config.options());
        pinnedOptions.put("host", pinnedAddress);
        return new ConnectorConfig(
            config.connectorId(),
            java.util.Map.copyOf(pinnedOptions),
            config.secret(),
            config.timeout());
    }

    public static void validateHost(
        String connectorId,
        String host,
        HostResolver resolver
    ) {
        if ("sqlite".equals(connectorId) || "dynamodb".equals(connectorId)) {
            return;
        }
        DestinationPolicy.validate(connectorId, host, resolver);
    }

    public interface HostResolver {
        List<InetAddress> resolve(String hostname) throws UnknownHostException;
    }

    private static final HostResolver DEFAULT_HOST_RESOLVER = hostname -> {
        InetAddress[] addresses = InetAddress.getAllByName(hostname);
        return addresses == null ? java.util.List.of() : java.util.List.of(addresses);
    };

    private static String port(URI uri, String connectorId) {
        if (uri.getPort() > 0) {
            return Integer.toString(uri.getPort());
        }
        return switch (connectorId) {
            case "postgresql" -> "5432";
            case "mysql" -> "3306";
            case "mariadb" -> "3306";
            case "sqlserver" -> "1433";
            case "mongodb" -> "27017";
            case "redis" -> "6379";
            case "cassandra" -> "9042";
            case "couchdb" -> "5984";
            case "couchbase" -> "11210";
            default -> "";
        };
    }

    private static void parseQuery(Map<String, String> options, URI uri) {
        if (uri.getRawQuery() == null) {
            return;
        }
        for (String part : uri.getRawQuery().split("&")) {
            int separator = part.indexOf('=');
            if (separator > 0) {
                String name = decode(part.substring(0, separator));
                String value = decode(part.substring(separator + 1));
                if (name.matches("(?i)password|passwd|pwd|secret|token|authorization")) {
                    throw new IllegalArgumentException(
                        "Sensitive URI parameters must use a secret reference");
                }
                options.put(name, value);
            }
        }
    }

    private static String decode(String value) {
        try {
            return java.net.URLDecoder.decode(value, java.nio.charset.StandardCharsets.UTF_8);
        } catch (RuntimeException error) {
            throw new IllegalArgumentException("Malformed URI escaped value");
        }
    }
}
