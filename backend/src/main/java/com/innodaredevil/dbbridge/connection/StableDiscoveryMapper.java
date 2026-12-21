package com.innodaredevil.dbbridge.connection;

import com.innodaredevil.dbbridge.engine.connector.mariadb.MariaDbDiscovery;
import com.innodaredevil.dbbridge.engine.connector.mongodb.MongoDbDiscovery;
import com.innodaredevil.dbbridge.engine.connector.mysql.MySqlDiscovery;
import com.innodaredevil.dbbridge.engine.connector.postgresql.PostgreSqlDiscovery;
import com.innodaredevil.dbbridge.engine.connector.sqlite.SqliteDiscovery;
import com.innodaredevil.dbbridge.engine.connector.sqlserver.SqlServerDiscovery;
import java.util.List;
import java.util.Map;

final class StableDiscoveryMapper {
    private StableDiscoveryMapper() {
    }

    static DiscoveryDtos.Response map(String provider, Object discovery) {
        if (discovery instanceof PostgreSqlDiscovery pg) {
            return sql(provider, pg.namespaces(), pg.tables().stream()
                .map(table -> sqlEntity(table.namespace(), table.name(), table.type(),
                    table.columns().stream().map(column ->
                        new DiscoveryDtos.Field(column.name(), column.dataType(),
                            column.nativeType(), column.position(),
                            column.nullable(), 1.0)).toList(),
                    table.primaryKeys().stream().map(key -> key.column()).toList(),
                    table.indexes().stream().map(index -> index.name()).toList()))
                .toList());
        }
        if (discovery instanceof MySqlDiscovery mysql) {
            return sql(provider, mysql.namespaces(), mysql.tables().stream()
                .map(table -> sqlEntity(table.namespace(), table.name(), table.type(),
                    table.columns().stream().map(column ->
                        new DiscoveryDtos.Field(column.name(), column.dataType(),
                            column.nativeType(), column.position(),
                            column.nullable(), 1.0)).toList(),
                    table.primaryKeys().stream().map(key -> key.column()).toList(),
                    table.indexes().stream().map(index -> index.name()).toList()))
                .toList());
        }
        if (discovery instanceof MariaDbDiscovery mariadb) {
            return new DiscoveryDtos.Response(
                provider,
                mariadb.namespaces(),
                mariadb.tables().stream()
                    .map(table -> sqlEntity(table.namespace(), table.name(), table.type(),
                        table.columns().stream().map(column ->
                            new DiscoveryDtos.Field(column.name(), column.dataType(),
                                column.nativeType(), column.position(),
                                column.nullable(), 1.0)).toList(),
                        table.primaryKeys().stream().map(key -> key.column()).toList(),
                        table.indexes().stream().map(index -> index.name()).toList()))
                    .toList(),
                List.of(),
                List.of(),
                Map.of("samplingConfidence", 1.0,
                    "serverVersion", mariadb.serverVersion(),
                    "sqlMode", mariadb.sqlMode()));
        }
        if (discovery instanceof SqliteDiscovery sqlite) {
            return sql(provider, sqlite.namespaces(), sqlite.tables().stream()
                .map(table -> sqlEntity(table.namespace(), table.name(), table.type(),
                    table.columns().stream().map(column ->
                        new DiscoveryDtos.Field(column.name(), column.dataType(),
                            column.nativeType(), column.position(),
                            column.nullable(), 1.0)).toList(),
                    table.primaryKeys().stream().map(key -> key.column()).toList(),
                    table.indexes().stream().map(index -> index.name()).toList()))
                .toList());
        }
        if (discovery instanceof SqlServerDiscovery sqlserver) {
            List<String> warnings = sqlserver.warnings().stream()
                .map(w -> w.code() + ": " + w.detail()).toList();
            return new DiscoveryDtos.Response(
                provider,
                sqlserver.namespaces(),
                sqlserver.tables().stream()
                    .map(table -> sqlEntity(table.namespace(), table.name(), table.type(),
                        table.columns().stream().map(column ->
                            new DiscoveryDtos.Field(column.name(), column.dataType(),
                                column.nativeType(), column.position(),
                                column.nullable(), 1.0)).toList(),
                        table.primaryKeys().stream().map(key -> key.column()).toList(),
                        table.indexes().stream().map(index -> index.name()).toList()))
                    .toList(),
                List.of(),
                warnings,
                Map.of("samplingConfidence", 1.0));
        }
        if (discovery instanceof MongoDbDiscovery mongo) {
            List<DiscoveryDtos.Entity> entities = mongo.collections().stream()
                .map(collection -> new DiscoveryDtos.Entity(
                    collection.database(), collection.name(), collection.type(),
                    collection.fields().stream().map(field -> {
                        double total = field.presentCount() + field.missingCount();
                        double confidence = total == 0 ? 0 : field.presentCount() / total;
                        return new DiscoveryDtos.Field(field.name(),
                            field.bsonTypes().isEmpty() ? "unknown"
                                : String.join("|", field.bsonTypes()),
                            "BSON", 0, false, confidence);
                    }).toList(),
                    List.of(),
                    collection.indexes().stream().map(index -> index.name()).toList()))
                .toList();
            return new DiscoveryDtos.Response(
                provider, mongo.databases(), entities, List.of(),
                List.of("Nested document fields are not recursively profiled."),
                Map.of("sampling", "top-level fields"));
        }
        DiscoveryDtos.Response nosql = NoSqlDiscoveryMapper.map(provider, discovery);
        if (nosql != null) {
            return nosql;
        }
        throw new IllegalArgumentException("Unsupported discovery result");
    }

    private static DiscoveryDtos.Response sql(
        String provider,
        List<String> namespaces,
        List<DiscoveryDtos.Entity> entities
    ) {
        return new DiscoveryDtos.Response(
            provider, namespaces, entities, List.of(),
            List.of(), Map.of("samplingConfidence", 1.0));
    }

    private static DiscoveryDtos.Entity sqlEntity(
        String namespace,
        String name,
        String type,
        List<DiscoveryDtos.Field> fields,
        List<String> primaryKeys,
        List<String> indexes
    ) {
        return new DiscoveryDtos.Entity(
            namespace, name, type, fields, primaryKeys, indexes);
    }
}
