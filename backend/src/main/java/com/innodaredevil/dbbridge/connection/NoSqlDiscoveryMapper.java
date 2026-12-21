package com.innodaredevil.dbbridge.connection;

import com.innodaredevil.dbbridge.engine.connector.cassandra.CassandraDiscovery;
import com.innodaredevil.dbbridge.engine.connector.couchbase.CouchbaseDiscovery;
import com.innodaredevil.dbbridge.engine.connector.couchdb.CouchDbDiscovery;
import com.innodaredevil.dbbridge.engine.connector.dynamodb.DynamoDbDiscovery;
import com.innodaredevil.dbbridge.engine.connector.redis.RedisDiscovery;
import java.util.List;
import java.util.Map;

final class NoSqlDiscoveryMapper {
    private NoSqlDiscoveryMapper() {}

    static DiscoveryDtos.Response map(String provider, Object discovery) {
        if (discovery instanceof RedisDiscovery redis) {
            List<DiscoveryDtos.Field> fields = redis.typeCounts().entrySet().stream()
                .map(e -> new DiscoveryDtos.Field(e.getKey(), "redis_type", e.getKey(), 0, true, 1.0))
                .toList();
            DiscoveryDtos.Entity entity = new DiscoveryDtos.Entity(
                "db" + redis.database(), redis.keyPattern(), "keyspace", fields, List.of(), List.of());
            return new DiscoveryDtos.Response(
                provider, List.of("db" + redis.database()), List.of(entity), List.of(),
                redis.limitations(), Map.of(
                    "sampledKeyCount", redis.sampledKeyCount(),
                    "typeCounts", redis.typeCounts()));
        }
        if (discovery instanceof CassandraDiscovery cassandra) {
            List<DiscoveryDtos.Entity> entities = cassandra.tables().stream()
                .map(t -> new DiscoveryDtos.Entity(
                    t.keyspace(), t.name(), "table",
                    t.columns().stream().map(c -> new DiscoveryDtos.Field(
                        c.name(), c.cqlType(), c.cqlType(), 0, !c.partitionKey() && !c.clusteringKey(), 1.0))
                        .toList(),
                    t.partitionKeys(), t.clusteringKeys()))
                .toList();
            return new DiscoveryDtos.Response(
                provider, cassandra.keyspaces(), entities, List.of(),
                cassandra.limitations(), Map.of("consistencyLevel", cassandra.consistencyLevel()));
        }
        if (discovery instanceof CouchDbDiscovery couchdb) {
            DiscoveryDtos.Entity entity = new DiscoveryDtos.Entity(
                couchdb.database(), couchdb.database(), "database",
                List.of(), List.of("_id"), List.of());
            return new DiscoveryDtos.Response(
                provider, couchdb.databases(), List.of(entity), List.of(),
                couchdb.limitations(), Map.of(
                    "docCount", couchdb.docCount(),
                    "attachmentPolicy", couchdb.attachmentPolicy(),
                    "revisionPolicy", couchdb.revisionPolicy()));
        }
        if (discovery instanceof DynamoDbDiscovery dynamodb) {
            List<DiscoveryDtos.Entity> entities = dynamodb.activeTable() == null
                ? dynamodb.tables().stream()
                    .map(name -> new DiscoveryDtos.Entity(
                        dynamodb.region(), name, "table", List.of(), List.of(), List.of()))
                    .toList()
                : List.of(new DiscoveryDtos.Entity(
                    dynamodb.region(), dynamodb.activeTable().name(), "table",
                    dynamodb.activeTable().attributeTypes().entrySet().stream()
                        .map(e -> new DiscoveryDtos.Field(e.getKey(), e.getValue(), e.getValue(), 0, false, 1.0))
                        .toList(),
                    dynamodb.activeTable().keySchema().stream()
                        .map(DynamoDbDiscovery.KeyElement::attributeName).toList(),
                    dynamodb.activeTable().secondaryIndexes()));
            return new DiscoveryDtos.Response(
                provider, List.of(dynamodb.region()), entities, List.of(),
                dynamodb.limitations(), Map.of("tableCount", dynamodb.tables().size()));
        }
        if (discovery instanceof CouchbaseDiscovery couchbase) {
            List<DiscoveryDtos.Entity> entities = couchbase.scopes().stream()
                .flatMap(scope -> scope.collections().stream()
                    .map(col -> new DiscoveryDtos.Entity(
                        couchbase.bucket() + "." + scope.name(), col, "collection",
                        List.of(), List.of(), List.of())))
                .toList();
            return new DiscoveryDtos.Response(
                provider, List.of(couchbase.bucket()), entities, List.of(),
                couchbase.limitations(), Map.of("scope", couchbase.scope()));
        }
        return null;
    }
}
