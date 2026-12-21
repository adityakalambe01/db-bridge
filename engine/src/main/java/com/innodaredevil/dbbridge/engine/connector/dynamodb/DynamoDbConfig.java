package com.innodaredevil.dbbridge.engine.connector.dynamodb;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import java.net.URI;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.core.client.config.ClientOverrideConfiguration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.retries.AdaptiveRetryStrategy;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.DynamoDbClientBuilder;

final class DynamoDbConfig {
    private static final Set<String> ALLOWED_OPTIONS = Set.of(
        "region", "endpointOverride", "table", "pageSize",
        "consistentRead", "maxRetries");

    private DynamoDbConfig() {}

    static Settings parse(ConnectorConfig config) {
        if (config == null || !"dynamodb".equals(config.connectorId())) {
            throw configuration("Config is not for the DynamoDB provider");
        }
        Map<String, String> options = config.options();
        if (options.keySet().stream().anyMatch(key -> !ALLOWED_OPTIONS.contains(key))) {
            throw configuration("DynamoDB config contains an unsupported option");
        }
        if (config.secret() != null) {
            throw configuration(
                "DynamoDB uses the standard AWS credential provider chain; do not store static keys in config");
        }
        String regionStr = required(options, "region");
        if (!regionStr.matches("[a-z]{2}-[a-z0-9-]+-[0-9]")) {
            throw configuration("DynamoDB region format is invalid");
        }
        Region region = Region.of(regionStr);
        URI endpoint = parseEndpoint(options.get("endpointOverride"));
        String table = options.get("table");
        if (table != null && !table.isBlank() && !isValidTableName(table.trim())) {
            throw configuration("DynamoDB table name is invalid");
        }
        int pageSize = integer(options, "pageSize", 100);
        if (pageSize < 1 || pageSize > 1_000) {
            throw configuration("DynamoDB pageSize must be between 1 and 1000");
        }
        boolean consistentRead = Boolean.parseBoolean(
            options.getOrDefault("consistentRead", "false").trim());
        int maxRetries = integer(options, "maxRetries", 5);
        if (maxRetries < 0 || maxRetries > 10) {
            throw configuration("DynamoDB maxRetries must be between 0 and 10");
        }
        Duration timeout = config.timeout() == null
            ? Duration.ofSeconds(10) : config.timeout();
        if (timeout.isNegative() || timeout.isZero()) {
            throw configuration("DynamoDB timeout must be positive");
        }
        return new Settings(
            region, endpoint,
            table == null || table.isBlank() ? null : table.trim(),
            pageSize, consistentRead, maxRetries, timeout);
    }

    static DynamoDbClient createClient(Settings settings) {
        AdaptiveRetryStrategy retryStrategy = AdaptiveRetryStrategy.builder()
            .maxAttempts(settings.maxRetries() + 1)
            .build();
        ClientOverrideConfiguration override = ClientOverrideConfiguration.builder()
            .apiCallTimeout(settings.timeout())
            .apiCallAttemptTimeout(settings.timeout())
            .retryStrategy(retryStrategy)
            .build();
        DynamoDbClientBuilder builder = DynamoDbClient.builder()
            .region(settings.region())
            .credentialsProvider(DefaultCredentialsProvider.create())
            .overrideConfiguration(override);
        if (settings.endpointOverride() != null) {
            builder.endpointOverride(settings.endpointOverride());
        }
        return builder.build();
    }

    static URI parseEndpoint(String raw) {
        if (raw == null || raw.isBlank()) return null;
        URI uri;
        try {
            uri = URI.create(raw.trim());
        } catch (IllegalArgumentException error) {
            throw configuration("DynamoDB endpointOverride is not a valid URI");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        boolean isLoopback = "localhost".equals(host) || "127.0.0.1".equals(host)
            || "::1".equals(host) || "[::1]".equals(host);
        if ("http".equals(scheme) && !isLoopback) {
            throw configuration(
                "Plaintext HTTP endpointOverride is only permitted for localhost/DynamoDB Local");
        }
        if (!"http".equals(scheme) && !"https".equals(scheme)) {
            throw configuration("DynamoDB endpointOverride scheme must be http or https");
        }
        if (uri.getUserInfo() != null) {
            throw configuration("DynamoDB endpointOverride must not contain credentials");
        }
        return uri;
    }

    static boolean isValidTableName(String name) {
        return name != null && name.matches("[A-Za-z0-9_.-]{3,255}");
    }

    static String required(Map<String, String> options, String name) {
        String value = options.get(name);
        if (value == null || value.isBlank()) {
            throw configuration("DynamoDB '" + name + "' is required");
        }
        return value.trim();
    }

    private static int integer(Map<String, String> options, String name, int fallback) {
        String value = options.get(name);
        if (value == null || value.isBlank()) return fallback;
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException error) {
            throw configuration("DynamoDB '" + name + "' must be an integer");
        }
    }

    static ConnectorException configuration(String detail) {
        return new ConnectorException(
            ConnectorException.ErrorCategory.CONFIGURATION,
            "DYNAMODB_CONFIG", false, detail);
    }

    record Settings(
        Region region, URI endpointOverride, String table,
        int pageSize, boolean consistentRead, int maxRetries, Duration timeout
    ) {}
}
