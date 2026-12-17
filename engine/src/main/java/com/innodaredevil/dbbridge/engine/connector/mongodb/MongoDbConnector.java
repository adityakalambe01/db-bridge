package com.innodaredevil.dbbridge.engine.connector.mongodb;

import com.innodaredevil.dbbridge.engine.connector.ConnectorCapabilities;
import com.innodaredevil.dbbridge.engine.connector.ConnectorCapability;
import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorFamily;
import com.innodaredevil.dbbridge.engine.connector.ConnectorMetadata;
import com.innodaredevil.dbbridge.engine.connector.DocumentConnector;
import com.mongodb.client.MongoClient;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

public final class MongoDbConnector implements DocumentConnector {
    private static final ConnectorCapabilities CAPABILITIES =
        new ConnectorCapabilities(true, true, true, true,
            false, false, false, true, false, true);
    private final Function<String, String> secretResolver;

    public MongoDbConnector() {
        this(MongoDbConfig.environmentSecretResolver());
    }

    public MongoDbConnector(Function<String, String> secretResolver) {
        this.secretResolver = secretResolver == null
            ? MongoDbConfig.environmentSecretResolver() : secretResolver;
    }

    @Override
    public ConnectorMetadata metadata() {
        return new ConnectorMetadata(
            "mongodb", "MongoDB", ConnectorFamily.DOCUMENT,
            "MongoDB Java Driver", "5.6.2", "1",
            new ConnectorConfig.ConfigSchema(List.of(
                new ConnectorConfig.ConfigField(
                    "host", "Host", ConnectorConfig.FieldKind.HOST, true, false),
                new ConnectorConfig.ConfigField(
                    "port", "Port", ConnectorConfig.FieldKind.INTEGER, false, false),
                new ConnectorConfig.ConfigField(
                    "database", "Database", ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField(
                    "username", "Username", ConnectorConfig.FieldKind.STRING, false, false),
                new ConnectorConfig.ConfigField(
                    "authDatabase", "Authentication database",
                    ConnectorConfig.FieldKind.STRING, false, false),
                new ConnectorConfig.ConfigField(
                    "tlsMode", "TLS mode", ConnectorConfig.FieldKind.STRING, false, false),
                new ConnectorConfig.ConfigField(
                    "tlsCAFile", "TLS CA certificate file",
                    ConnectorConfig.FieldKind.STRING, false, false),
                new ConnectorConfig.ConfigField(
                    "writeConcern", "Write concern",
                    ConnectorConfig.FieldKind.STRING, false, false),
                new ConnectorConfig.ConfigField(
                    "fieldScanMode", "Field profiling mode",
                    ConnectorConfig.FieldKind.STRING, false, false),
                new ConnectorConfig.ConfigField(
                    "fieldScanLimit", "Field profiling sample limit",
                    ConnectorConfig.FieldKind.INTEGER, false, false))),
            CAPABILITIES);
    }

    @Override
    public Set<ConnectorCapability> implementedCapabilities() {
        return Set.of(
            ConnectorCapability.CONNECTION_TEST,
            ConnectorCapability.DISCOVERY,
            ConnectorCapability.BOUNDED_READ,
            ConnectorCapability.BOUNDED_WRITE,
            ConnectorCapability.BULK_OPERATIONS,
            ConnectorCapability.VALIDATION);
    }

    public void testConnection(ConnectorConfig config) {
        MongoDbConfig.ConnectionSettings settings =
            MongoDbConfig.settings(config, secretResolver);
        try (MongoClient ignored = settings.client()) {
            settings.client().getDatabase(settings.database())
                .runCommand(new org.bson.Document("ping", 1));
        } catch (RuntimeException error) {
            throw MongoDbCatalog.mongoError(error);
        }
    }

    public MongoDbDiscovery discover(ConnectorConfig config) {
        return MongoDbCatalog.discover(config, secretResolver);
    }

    public MongoDbReader openReader(
        ConnectorConfig config, String database, String collection
    ) {
        return new MongoDbReader(config, secretResolver, database, collection);
    }

    public MongoDbWriter openWriter(
        ConnectorConfig config, String database, String collection
    ) {
        return new MongoDbWriter(config, secretResolver, database, collection);
    }

    public MongoDbDiscovery.MongoDbCollection profileCollection(
        ConnectorConfig config, String database, String collection
    ) {
        return MongoDbCatalog.profileCollection(
            config, secretResolver, database, collection);
    }

    public static ConnectorException dataError(String code, String detail) {
        return new ConnectorException(
            ConnectorException.ErrorCategory.DATA, code, false, detail);
    }
}
