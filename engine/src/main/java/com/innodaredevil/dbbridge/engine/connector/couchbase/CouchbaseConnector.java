package com.innodaredevil.dbbridge.engine.connector.couchbase;

import com.innodaredevil.dbbridge.engine.connector.ConnectorCapabilities;
import com.innodaredevil.dbbridge.engine.connector.ConnectorCapability;
import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorFamily;
import com.innodaredevil.dbbridge.engine.connector.ConnectorMetadata;
import com.innodaredevil.dbbridge.engine.connector.DocumentConnector;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

public final class CouchbaseConnector implements DocumentConnector {
    private static final ConnectorCapabilities CAPABILITIES =
        new ConnectorCapabilities(true, true, true, true,
            false, false, false, false, false, true);
    private final Function<String, String> secretResolver;

    public CouchbaseConnector() {
        this(CouchbaseConfig.environmentSecretResolver());
    }

    public CouchbaseConnector(Function<String, String> secretResolver) {
        this.secretResolver = secretResolver == null
            ? CouchbaseConfig.environmentSecretResolver() : secretResolver;
    }

    @Override
    public ConnectorMetadata metadata() {
        return new ConnectorMetadata(
            "couchbase", "Couchbase", ConnectorFamily.DOCUMENT,
            "Couchbase Java SDK", "3.7.8", "1",
            new ConnectorConfig.ConfigSchema(List.of(
                new ConnectorConfig.ConfigField(
                    "connectionString", "Connection string",
                    ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField(
                    "bucket", "Bucket", ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField(
                    "scope", "Scope", ConnectorConfig.FieldKind.STRING, false, false),
                new ConnectorConfig.ConfigField(
                    "collection", "Collection", ConnectorConfig.FieldKind.STRING, false, false),
                new ConnectorConfig.ConfigField(
                    "username", "Username", ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField(
                    "tlsMode", "TLS mode", ConnectorConfig.FieldKind.STRING, false, false),
                new ConnectorConfig.ConfigField(
                    "tlsCAFile", "TLS CA certificate file",
                    ConnectorConfig.FieldKind.STRING, false, false),
                new ConnectorConfig.ConfigField(
                    "pageSize", "Query page size", ConnectorConfig.FieldKind.INTEGER, false, false),
                new ConnectorConfig.ConfigField(
                    "conflictPolicy", "Conflict policy",
                    ConnectorConfig.FieldKind.STRING, false, false))),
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
        CouchbaseCatalog.testConnection(config, secretResolver);
    }

    public CouchbaseDiscovery discover(ConnectorConfig config) {
        return CouchbaseCatalog.discover(config, secretResolver);
    }

    public CouchbaseReader openReader(ConnectorConfig config) {
        return new CouchbaseReader(config, secretResolver);
    }

    public CouchbaseWriter openWriter(ConnectorConfig config) {
        return new CouchbaseWriter(config, secretResolver);
    }
}
