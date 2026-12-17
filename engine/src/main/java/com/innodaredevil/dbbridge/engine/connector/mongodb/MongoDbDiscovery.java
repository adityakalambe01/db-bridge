package com.innodaredevil.dbbridge.engine.connector.mongodb;

import java.util.List;
import java.util.Map;

public record MongoDbDiscovery(
    List<String> databases,
    List<MongoDbCollection> collections
) {
    public MongoDbDiscovery {
        databases = List.copyOf(databases);
        collections = List.copyOf(collections);
    }

    public record MongoDbCollection(
        String database,
        String name,
        String type,
        List<MongoDbField> fields,
        List<MongoDbIndex> indexes,
        Map<String, Object> profiling
    ) {
        public MongoDbCollection {
            fields = List.copyOf(fields);
            indexes = List.copyOf(indexes);
            profiling = Map.copyOf(profiling);
        }
    }

    public record MongoDbField(
        String name,
        List<String> bsonTypes,
        long presentCount,
        long missingCount,
        long nullCount
    ) {
        public MongoDbField {
            bsonTypes = List.copyOf(bsonTypes);
        }
    }

    public record MongoDbIndex(
        String name,
        Map<String, Object> keys,
        boolean unique,
        Map<String, Object> vendorMetadata
    ) {
        public MongoDbIndex {
            keys = Map.copyOf(keys);
            vendorMetadata = Map.copyOf(vendorMetadata);
        }
    }
}
