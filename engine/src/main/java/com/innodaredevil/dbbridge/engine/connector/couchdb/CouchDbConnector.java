package com.innodaredevil.dbbridge.engine.connector.couchdb;

import com.innodaredevil.dbbridge.engine.connector.ConnectorCapabilities;
import com.innodaredevil.dbbridge.engine.connector.ConnectorCapability;
import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorFamily;
import com.innodaredevil.dbbridge.engine.connector.ConnectorMetadata;
import com.innodaredevil.dbbridge.engine.connector.DocumentConnector;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

public final class CouchDbConnector implements DocumentConnector {
    private static final ConnectorCapabilities CAPABILITIES =
        new ConnectorCapabilities(true, true, true, true,
            false, false, false, true, false, true);
    private final Function<String, String> secretResolver;

    public CouchDbConnector() {
        this(CouchDbConfig.environmentSecretResolver());
    }

    public CouchDbConnector(Function<String, String> secretResolver) {
        this.secretResolver = secretResolver == null
            ? CouchDbConfig.environmentSecretResolver() : secretResolver;
    }

    @Override
    public ConnectorMetadata metadata() {
        return new ConnectorMetadata(
            "couchdb", "Apache CouchDB", ConnectorFamily.DOCUMENT,
            "JDK HttpClient CouchDB Adapter", "1.0", "1",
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
                    "tlsMode", "TLS mode", ConnectorConfig.FieldKind.STRING, false, false),
                new ConnectorConfig.ConfigField(
                    "tlsCAFile", "TLS CA certificate file", ConnectorConfig.FieldKind.STRING, false, false),
                new ConnectorConfig.ConfigField(
                    "pageSize", "Pagination page size", ConnectorConfig.FieldKind.INTEGER, false, false),
                new ConnectorConfig.ConfigField(
                    "attachmentPolicy", "Attachment policy", ConnectorConfig.FieldKind.STRING, false, false),
                new ConnectorConfig.ConfigField(
                    "revisionPolicy", "Revision policy", ConnectorConfig.FieldKind.STRING, false, false),
                new ConnectorConfig.ConfigField(
                    "conflictPolicy", "Conflict policy", ConnectorConfig.FieldKind.STRING, false, false))),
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
        CouchDbCatalog.testConnection(config, secretResolver);
    }

    public CouchDbDiscovery discover(ConnectorConfig config) {
        return CouchDbCatalog.discover(config, secretResolver);
    }

    public CouchDbReader openReader(ConnectorConfig config) {
        return new CouchDbReader(config, secretResolver);
    }

    public CouchDbWriter openWriter(ConnectorConfig config) {
        return new CouchDbWriter(config, secretResolver);
    }
}
