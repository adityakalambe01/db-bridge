package com.innodaredevil.dbbridge.engine.connector.mongodb;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import com.mongodb.MongoBulkWriteException;
import com.mongodb.client.MongoClient;
import com.mongodb.client.model.InsertManyOptions;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.bson.Document;

public final class MongoDbWriter
    implements ConnectorLifecycle.BoundedWriter<Map<String, Object>> {
    private final MongoClient client;
    private final String database;
    private final String collection;
    private final com.mongodb.WriteConcern writeConcern;
    private boolean closed;

    MongoDbWriter(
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
        this.writeConcern = settings.writeConcern();
        client = settings.client();
    }

    @Override
    public void write(
        List<Map<String, Object>> records, ConnectorLifecycle.BatchLimit limit
    ) {
        if (closed) throw dataError("MONGODB_WRITER_CLOSED");
        if (records == null) throw dataError("MONGODB_NULL_BATCH");
        if (limit == null) throw dataError("MONGODB_NULL_BATCH_LIMIT");
        if (records.isEmpty()) return;
        if (records.size() > limit.maxRecords()) {
            throw dataError("MONGODB_BATCH_TOO_LARGE");
        }
        List<Document> documents = new ArrayList<>(records.size());
        int totalBytes = 0;
        for (Map<String, Object> record : records) {
            if (record == null) throw dataError("MONGODB_NULL_RECORD");
            int recordBytes = MongoDbReader.serializedSize(record);
            if (recordBytes > MongoDbReader.MAX_DOCUMENT_BYTES) {
                throw dataError("MONGODB_DOCUMENT_TOO_LARGE");
            }
            if (recordBytes > limit.maxBytes()) {
                throw dataError("MONGODB_RECORD_TOO_LARGE");
            }
            try {
                totalBytes = Math.addExact(totalBytes, recordBytes);
            } catch (ArithmeticException error) {
                throw dataError("MONGODB_BATCH_TOO_LARGE");
            }
            if (totalBytes > limit.maxBytes()) {
                throw dataError("MONGODB_BATCH_TOO_LARGE");
            }
            documents.add(record instanceof Document document
                ? document : new Document(record));
        }
        try {
            InsertManyOptions options = new InsertManyOptions()
                .ordered(false)
                .bypassDocumentValidation(false);
            client.getDatabase(database).getCollection(collection)
                .withWriteConcern(writeConcern)
                .insertMany(documents, options);
        } catch (MongoBulkWriteException error) {
            throw MongoDbCatalog.mongoError(error);
        } catch (RuntimeException error) {
            throw MongoDbCatalog.mongoError(error);
        }
    }

    @Override
    public void flush() {
        if (closed) throw dataError("MONGODB_WRITER_CLOSED");
        try {
            client.getDatabase(database).runCommand(new Document("ping", 1));
        } catch (RuntimeException error) {
            throw MongoDbCatalog.mongoError(error);
        }
    }

    @Override
    public void cancel() {
        close();
    }

    @Override
    public void close() {
        if (closed) return;
        client.close();
        closed = true;
    }

    public boolean isClosed() {
        return closed;
    }

    private static ConnectorException dataError(String code) {
        return new ConnectorException(
            ConnectorException.ErrorCategory.DATA, code, false,
            "MongoDB bounded write failed");
    }
}
