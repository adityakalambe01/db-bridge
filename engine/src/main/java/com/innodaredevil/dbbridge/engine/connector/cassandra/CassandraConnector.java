package com.innodaredevil.dbbridge.engine.connector.cassandra;

import com.innodaredevil.dbbridge.engine.connector.ConnectorCapabilities;
import com.innodaredevil.dbbridge.engine.connector.ConnectorCapability;
import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorFamily;
import com.innodaredevil.dbbridge.engine.connector.ConnectorMetadata;
import com.innodaredevil.dbbridge.engine.connector.WideColumnConnector;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

public final class CassandraConnector implements WideColumnConnector {
    private static final ConnectorCapabilities CAPABILITIES =
        new ConnectorCapabilities(true, true, true, true,
            false, false, false, false, false, true);
    private final Function<String, String> secretResolver;

    public CassandraConnector() {
        this(CassandraConfig.environmentSecretResolver());
    }

    public CassandraConnector(Function<String, String> secretResolver) {
        this.secretResolver = secretResolver == null
            ? CassandraConfig.environmentSecretResolver() : secretResolver;
    }

    @Override
    public ConnectorMetadata metadata() {
        return new ConnectorMetadata(
            "cassandra", "Apache Cassandra", ConnectorFamily.WIDE_COLUMN,
            "Apache Cassandra Java Driver", "4.19.2", "1",
            new ConnectorConfig.ConfigSchema(List.of(
                new ConnectorConfig.ConfigField(
                    "contactPoints", "Contact points", ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField(
                    "port", "Port", ConnectorConfig.FieldKind.INTEGER, false, false),
                new ConnectorConfig.ConfigField(
                    "keyspace", "Keyspace", ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField(
                    "localDatacenter", "Local datacenter", ConnectorConfig.FieldKind.STRING, true, false),
                new ConnectorConfig.ConfigField(
                    "table", "Table", ConnectorConfig.FieldKind.STRING, false, false),
                new ConnectorConfig.ConfigField(
                    "username", "Username", ConnectorConfig.FieldKind.STRING, false, false),
                new ConnectorConfig.ConfigField(
                    "tlsMode", "TLS mode", ConnectorConfig.FieldKind.STRING, false, false),
                new ConnectorConfig.ConfigField(
                    "tlsCAFile", "TLS CA certificate file", ConnectorConfig.FieldKind.STRING, false, false),
                new ConnectorConfig.ConfigField(
                    "pageSize", "Paging size", ConnectorConfig.FieldKind.INTEGER, false, false),
                new ConnectorConfig.ConfigField(
                    "consistencyLevel", "Consistency level", ConnectorConfig.FieldKind.STRING, false, false),
                new ConnectorConfig.ConfigField(
                    "allowFullScan", "Allow full table scan", ConnectorConfig.FieldKind.BOOLEAN, false, false),
                new ConnectorConfig.ConfigField(
                    "defaultTtlSeconds", "Default TTL (seconds)", ConnectorConfig.FieldKind.INTEGER, false, false))),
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
        CassandraCatalog.testConnection(config, secretResolver);
    }

    public CassandraDiscovery discover(ConnectorConfig config) {
        return CassandraCatalog.discover(config, secretResolver);
    }

    public CassandraReader openReader(
        ConnectorConfig config, String table, ByteBuffer pagingState
    ) {
        return new CassandraReader(config, secretResolver, table, pagingState);
    }

    public CassandraWriter openWriter(ConnectorConfig config, String table) {
        return new CassandraWriter(config, secretResolver, table);
    }
}
