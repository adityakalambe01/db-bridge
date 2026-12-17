package com.innodaredevil.dbbridge.engine.connector.mongodb;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import com.mongodb.MongoClientSettings;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoCursor;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.bson.BsonDocument;
import org.bson.BsonBinaryWriter;
import org.bson.Document;
import org.bson.codecs.BsonDocumentCodec;
import org.bson.codecs.EncoderContext;
import org.bson.io.BasicOutputBuffer;

public final class MongoDbReader
    implements ConnectorLifecycle.BoundedReader<Map<String, Object>> {
    public static final int MAX_DOCUMENT_BYTES = 16 * 1024 * 1024;

    private final MongoClient client;
    private final String database;
    private final String collection;
    private final boolean collectionExists;
    private MongoCursor<Document> cursor;
    private Document pendingDocument;
    private boolean closed;

    MongoDbReader(
        ConnectorConfig config, Function<String, String> secretResolver,
        String database, String collection
    ) {
        MongoDbConfig.ConnectionSettings settings =
            MongoDbConfig.settings(config, secretResolver);
        if (database != null && !settings.database().equals(database)) {
            throw MongoDbConfig.configuration("MongoDB namespace does not match configured database");
        }
        if (collection == null || collection.isBlank()) {
            throw MongoDbConfig.configuration("MongoDB collection is required");
        }
        this.database = settings.database();
        this.collection = collection;
        client = settings.client();
        try {
            boolean exists = false;
            for (String name : client.getDatabase(this.database).listCollectionNames()) {
                if (collection.equals(name)) {
                    exists = true;
                    break;
                }
            }
            collectionExists = exists;
            cursor = client.getDatabase(this.database).getCollection(collection).find().iterator();
        } catch (RuntimeException error) {
            close();
            throw MongoDbCatalog.mongoError(error);
        }
    }

    @Override
    public List<Map<String, Object>> readBatch(ConnectorLifecycle.BatchLimit limit) {
        if (closed) throw dataError("MONGODB_READER_CLOSED");
        if (limit == null) throw dataError("MONGODB_NULL_BATCH_LIMIT");
        if (!collectionExists) throw dataError("MONGODB_COLLECTION_NOT_FOUND");
        List<Map<String, Object>> records = new ArrayList<>();
        int totalBytes = 0;
        try {
            while (records.size() < limit.maxRecords()) {
                Document document = pendingDocument;
                if (document == null) {
                    if (!cursor.hasNext()) break;
                    document = cursor.next();
                } else {
                    pendingDocument = null;
                }
                int recordBytes = serializedSize(document);
                if (recordBytes > MAX_DOCUMENT_BYTES) {
                    throw dataError("MONGODB_DOCUMENT_TOO_LARGE");
                }
                if (recordBytes > limit.maxBytes()) {
                    throw dataError("MONGODB_RECORD_TOO_LARGE");
                }
                if (recordBytes > limit.maxBytes() - totalBytes) {
                    pendingDocument = document;
                    break;
                }
                try {
                    totalBytes = Math.addExact(totalBytes, recordBytes);
                } catch (ArithmeticException error) {
                    throw dataError("MONGODB_BATCH_TOO_LARGE");
                }
                if (totalBytes > limit.maxBytes()) {
                    throw dataError("MONGODB_BATCH_TOO_LARGE");
                }
                records.add(document);
            }
        } catch (ConnectorException error) {
            throw error;
        } catch (RuntimeException error) {
            close();
            throw MongoDbCatalog.mongoError(error);
        }
        return List.copyOf(records);
    }

    public static int serializedSize(Object value) {
        if (value == null) return 4;
        if (value instanceof Map<?, ?> map) {
            Document document;
            if (value instanceof Document bsonDocument) {
                document = bsonDocument;
            } else {
                document = new Document();
                for (Map.Entry<?, ?> entry : map.entrySet()) {
                    if (!(entry.getKey() instanceof String key)) {
                        throw dataError("MONGODB_FIELD_NAME_MUST_BE_STRING");
                    }
                    document.put(key, entry.getValue());
                }
            }
            try {
                BsonDocument bson = document.toBsonDocument(
                    Document.class, MongoClientSettings.getDefaultCodecRegistry());
                BasicOutputBuffer buffer = new BasicOutputBuffer();
                try (BsonBinaryWriter writer = new BsonBinaryWriter(buffer)) {
                    new BsonDocumentCodec().encode(
                        writer, bson, EncoderContext.builder().build());
                }
                return buffer.getSize();
            } catch (ConnectorException error) {
                throw error;
            } catch (RuntimeException error) {
                throw new ConnectorException(
                    ConnectorException.ErrorCategory.DATA,
                    "MONGODB_BSON_ENCODING", false,
                    "MongoDB record could not be encoded as BSON", error);
            }
        }
        throw dataError("MONGODB_UNSUPPORTED_SIZE_VALUE");
    }

    @Override
    public void cancel() {
        close();
    }

    @Override
    public void close() {
        if (closed) return;
        try {
            if (cursor != null) cursor.close();
        } finally {
            client.close();
            closed = true;
        }
    }

    public boolean isClosed() {
        return closed;
    }

    private static ConnectorException dataError(String code) {
        return new ConnectorException(
            ConnectorException.ErrorCategory.DATA, code, false,
            "MongoDB bounded read failed");
    }
}
