package com.innodaredevil.dbbridge.engine.connector.redis;

import com.innodaredevil.dbbridge.engine.connector.ConnectorCapabilities;
import com.innodaredevil.dbbridge.engine.connector.ConnectorCapability;
import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorFamily;
import com.innodaredevil.dbbridge.engine.connector.ConnectorMetadata;
import com.innodaredevil.dbbridge.engine.connector.KeyValueConnector;
import io.lettuce.core.RedisClient;
import io.lettuce.core.api.StatefulRedisConnection;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

public final class RedisConnector implements KeyValueConnector {
    private static final ConnectorCapabilities CAPABILITIES =
        new ConnectorCapabilities(true, true, true, true,
            false, false, false, false, false, true);
    private final Function<String, String> secretResolver;

    public RedisConnector() {
        this(RedisConfig.environmentSecretResolver());
    }

    public RedisConnector(Function<String, String> secretResolver) {
        this.secretResolver = secretResolver == null
            ? RedisConfig.environmentSecretResolver() : secretResolver;
    }

    @Override
    public ConnectorMetadata metadata() {
        return new ConnectorMetadata(
            "redis", "Redis", ConnectorFamily.KEY_VALUE,
            "Lettuce Redis Client", "6.3.2.RELEASE", "1",
            new ConnectorConfig.ConfigSchema(List.of(
                new ConnectorConfig.ConfigField(
                    "host", "Host", ConnectorConfig.FieldKind.HOST, true, false),
                new ConnectorConfig.ConfigField(
                    "port", "Port", ConnectorConfig.FieldKind.INTEGER, false, false),
                new ConnectorConfig.ConfigField(
                    "database", "Database index", ConnectorConfig.FieldKind.INTEGER, false, false),
                new ConnectorConfig.ConfigField(
                    "username", "ACL username", ConnectorConfig.FieldKind.STRING, false, false),
                new ConnectorConfig.ConfigField(
                    "tlsMode", "TLS mode", ConnectorConfig.FieldKind.STRING, false, false),
                new ConnectorConfig.ConfigField(
                    "tlsCAFile", "TLS truststore file", ConnectorConfig.FieldKind.STRING, false, false),
                new ConnectorConfig.ConfigField(
                    "keyPattern", "SCAN key pattern", ConnectorConfig.FieldKind.STRING, false, false),
                new ConnectorConfig.ConfigField(
                    "scanCount", "SCAN page count hint", ConnectorConfig.FieldKind.INTEGER, false, false),
                new ConnectorConfig.ConfigField(
                    "overwritePolicy", "Overwrite policy", ConnectorConfig.FieldKind.STRING, false, false),
                new ConnectorConfig.ConfigField(
                    "ttlPolicy", "TTL preservation policy", ConnectorConfig.FieldKind.STRING, false, false))),
            CAPABILITIES);
    }

    @Override
    public Set<ConnectorCapability> implementedCapabilities() {
        return Set.of(
            ConnectorCapability.CONNECTION_TEST,
            ConnectorCapability.DISCOVERY,
            ConnectorCapability.BOUNDED_READ,
            ConnectorCapability.BOUNDED_WRITE,
            ConnectorCapability.VALIDATION);
    }

    public void testConnection(ConnectorConfig config) {
        RedisConfig.Settings settings = RedisConfig.parse(config, secretResolver);
        RedisClient client = RedisConfig.createClient(settings);
        try (StatefulRedisConnection<String, String> connection = client.connect()) {
            connection.sync().ping();
        } catch (RuntimeException error) {
            throw RedisErrors.translate(error);
        } finally {
            client.shutdown();
        }
    }

    public RedisDiscovery discover(ConnectorConfig config) {
        return RedisCatalog.discover(config, secretResolver);
    }

    public RedisReader openReader(ConnectorConfig config) {
        return new RedisReader(config, secretResolver);
    }

    public RedisWriter openWriter(ConnectorConfig config) {
        return new RedisWriter(config, secretResolver);
    }
}
