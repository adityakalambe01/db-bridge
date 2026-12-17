package com.innodaredevil.dbbridge.engine.connector.mongodb;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.mongodb.MongoCommandException;
import com.mongodb.MongoSecurityException;
import com.mongodb.MongoTimeoutException;
import com.mongodb.MongoWriteException;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoCursor;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import org.bson.Document;

final class MongoDbCatalog {
    private MongoDbCatalog() {}

    static MongoDbDiscovery discover(
        ConnectorConfig config, Function<String, String> secretResolver
    ) {
        MongoDbConfig.ConnectionSettings settings =
            MongoDbConfig.settings(config, secretResolver);
        try (MongoClient client = settings.client()) {
            List<String> databases = new ArrayList<>();
            client.listDatabaseNames().into(databases);
            List<MongoDbDiscovery.MongoDbCollection> collections = new ArrayList<>();
            for (String name : client.getDatabase(settings.database()).listCollectionNames()) {
                collections.add(profileCollection(
                    client, settings.database(), name, settings.scanMode(), settings.scanLimit()));
            }
            return new MongoDbDiscovery(databases, collections);
        } catch (RuntimeException error) {
            throw mongoError(error);
        }
    }

    static MongoDbDiscovery.MongoDbCollection profileCollection(
        ConnectorConfig config, Function<String, String> secretResolver,
        String database, String collection
    ) {
        MongoDbConfig.ConnectionSettings settings =
            MongoDbConfig.settings(config, secretResolver);
        try (MongoClient client = settings.client()) {
            return profileCollection(client, database, collection,
                settings.scanMode(), settings.scanLimit());
        } catch (RuntimeException error) {
            throw mongoError(error);
        }
    }

    private static MongoDbDiscovery.MongoDbCollection profileCollection(
        MongoClient client, String database, String collection,
        String scanMode, int scanLimit
    ) {
        String type = "collection";
        for (Document entry : client.getDatabase(database).listCollections()) {
            if (collection.equals(entry.getString("name"))) {
                Object optionsType = entry.get("type");
                if (optionsType != null) type = optionsType.toString();
                break;
            }
        }
        FieldProfile profile = profileFields(
            client, database, collection, scanMode, scanLimit);
        List<MongoDbDiscovery.MongoDbIndex> indexes = new ArrayList<>();
        if (!"view".equals(type)) {
            for (Document index
                : client.getDatabase(database).getCollection(collection).listIndexes()) {
                Document key = index.get("key", Document.class);
                Map<String, Object> keyMap = key == null
                    ? Map.of() : new LinkedHashMap<>(key);
                Map<String, Object> vendor = new LinkedHashMap<>(index);
                vendor.remove("key");
                indexes.add(new MongoDbDiscovery.MongoDbIndex(
                    index.getString("name"), keyMap,
                    index.getBoolean("unique", false), Map.copyOf(vendor)));
            }
        }
        Map<String, Object> profiling = Map.of(
            "mode", scanMode,
            "fieldScope", "top-level BSON fields only",
            "requestedLimit", scanLimit,
            "complete", "FULL".equals(scanMode),
            "scannedDocuments", profile.scanned());
        return new MongoDbDiscovery.MongoDbCollection(
            database, collection, type, profile.fields(), indexes, profiling);
    }

    private static FieldProfile profileFields(
        MongoClient client, String database, String collection,
        String scanMode, int scanLimit
    ) {
        Map<String, FieldAccumulator> fields = new LinkedHashMap<>();
        long scanned = 0;
        boolean full = "FULL".equals(scanMode);
        try (MongoCursor<Document> cursor = client.getDatabase(database)
            .getCollection(collection).find().iterator()) {
            while (cursor.hasNext() && (full || scanned < scanLimit)) {
                Document document = cursor.next();
                scanned++;
                Set<String> present = new LinkedHashSet<>(document.keySet());
                for (String name : present) {
                    FieldAccumulator accumulator = fields.computeIfAbsent(
                        name, ignored -> new FieldAccumulator());
                    Object value = document.get(name);
                    accumulator.present++;
                    accumulator.types.add(bsonType(value));
                    if (value == null) accumulator.nullCount++;
                }
            }
        }
        List<MongoDbDiscovery.MongoDbField> result = new ArrayList<>();
        for (Map.Entry<String, FieldAccumulator> entry : fields.entrySet()) {
            FieldAccumulator accumulator = entry.getValue();
            result.add(new MongoDbDiscovery.MongoDbField(
                entry.getKey(), List.copyOf(accumulator.types.stream().sorted().toList()),
                accumulator.present, scanned - accumulator.present, accumulator.nullCount));
        }
        return new FieldProfile(scanned, result);
    }

    static String bsonType(Object value) {
        if (value == null) return "Null";
        if (value instanceof org.bson.types.ObjectId) return "ObjectId";
        if (value instanceof org.bson.types.Decimal128) return "Decimal128";
        if (value instanceof org.bson.types.Binary) return "Binary";
        if (value instanceof org.bson.BsonTimestamp) return "Timestamp";
        if (value instanceof java.util.Date) return "Date";
        if (value instanceof java.util.List) return "Array";
        if (value instanceof Document) return "Document";
        if (value instanceof String) return "String";
        if (value instanceof Integer) return "Int32";
        if (value instanceof Long) return "Int64";
        if (value instanceof Double) return "Double";
        if (value instanceof Float) return "Float";
        if (value instanceof Boolean) return "Boolean";
        return value.getClass().getSimpleName();
    }

    static ConnectorException mongoError(RuntimeException error) {
        if (error instanceof MongoTimeoutException) {
            return new ConnectorException(
                ConnectorException.ErrorCategory.TIMEOUT, "MONGODB_TIMEOUT",
                true, "MongoDB operation timed out", error);
        }
        if (error instanceof MongoSecurityException) {
            return new ConnectorException(
                ConnectorException.ErrorCategory.AUTHENTICATION, "MONGODB_AUTH",
                false, "MongoDB authentication or authorization failed", error);
        }
        if (error instanceof MongoCommandException command
            && command.getErrorCode() == 13) {
            return new ConnectorException(
                ConnectorException.ErrorCategory.AUTHORIZATION, "MONGODB_PERMISSION",
                false, "MongoDB permission denied", error);
        }
        if (error instanceof MongoCommandException command
            && command.getErrorCode() == 18) {
            return new ConnectorException(
                ConnectorException.ErrorCategory.AUTHENTICATION, "MONGODB_AUTH",
                false, "MongoDB authentication failed", error);
        }
        if (error instanceof com.mongodb.MongoBulkWriteException bulk) {
            String failures = bulk.getWriteErrors().stream()
                .map(writeError -> "index=" + writeError.getIndex()
                    + ",code=" + writeError.getCode())
                .distinct().toList().toString();
            return new ConnectorException(
                ConnectorException.ErrorCategory.DATA, "MONGODB_BULK_WRITE_ERROR",
                false, "MongoDB bulk write failed for " + failures, error);
        }
        if (error instanceof MongoWriteException) {
            return new ConnectorException(
                ConnectorException.ErrorCategory.DATA, "MONGODB_WRITE",
                false, "MongoDB write failed", error);
        }
        return new ConnectorException(
            ConnectorException.ErrorCategory.CONNECTION, "MONGODB_CONNECTION",
            true, "MongoDB operation failed", error);
    }

    private static final class FieldAccumulator {
        private long present;
        private long nullCount;
        private final Set<String> types = new LinkedHashSet<>();
    }

    private record FieldProfile(long scanned, List<MongoDbDiscovery.MongoDbField> fields) {}
}
