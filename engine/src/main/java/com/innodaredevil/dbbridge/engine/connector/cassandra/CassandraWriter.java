package com.innodaredevil.dbbridge.engine.connector.cassandra;

import com.datastax.oss.driver.api.core.CqlSession;
import com.datastax.oss.driver.api.core.cql.BoundStatement;
import com.datastax.oss.driver.api.core.cql.PreparedStatement;
import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class CassandraWriter
    implements ConnectorLifecycle.BoundedWriter<CassandraRow> {
    private final CqlSession session;
    private final CassandraConfig.Settings settings;
    private final String table;
    private final Map<List<String>, PreparedStatement> statementCache = new HashMap<>();
    private boolean closed;

    CassandraWriter(
        ConnectorConfig config, Function<String, String> secretResolver, String table
    ) {
        this.settings = CassandraConfig.parse(config, secretResolver);
        String target = table == null || table.isBlank() ? settings.table() : table.trim();
        if (target == null || target.isBlank()) {
            throw CassandraConfig.configuration("Cassandra table is required for writes");
        }
        if (!CassandraConfig.isValidIdentifier(target)) {
            throw CassandraConfig.configuration("Cassandra table name is invalid");
        }
        this.table = target;
        this.session = CassandraConfig.openSession(settings);
    }

    @Override
    public void write(List<CassandraRow> records, ConnectorLifecycle.BatchLimit limit) {
        if (closed) {
            throw CassandraErrors.dataError("CASSANDRA_WRITER_CLOSED",
                "Cassandra writer is closed");
        }
        if (records == null) {
            throw CassandraErrors.dataError("CASSANDRA_NULL_BATCH", "Batch is required");
        }
        if (limit == null) {
            throw CassandraErrors.dataError("CASSANDRA_NULL_BATCH_LIMIT",
                "Batch limit is required");
        }
        if (records.isEmpty()) return;
        validateBatch(records, limit);
        try {
            for (CassandraRow row : records) {
                writeRow(row);
            }
        } catch (RuntimeException error) {
            throw CassandraErrors.translate(error, "bounded write");
        }
    }

    private void validateBatch(
        List<CassandraRow> records, ConnectorLifecycle.BatchLimit limit
    ) {
        if (records.size() > limit.maxRecords()) {
            throw CassandraErrors.dataError("CASSANDRA_BATCH_TOO_LARGE",
                "Cassandra batch exceeds maximum record count");
        }
        int totalBytes = 0;
        for (CassandraRow row : records) {
            if (row == null) {
                throw CassandraErrors.dataError("CASSANDRA_NULL_RECORD",
                    "Cassandra row must not be null");
            }
            int size = row.serializedSize();
            if (size > limit.maxBytes()) {
                throw CassandraErrors.dataError("CASSANDRA_RECORD_TOO_LARGE",
                    "Cassandra row exceeds batch byte limit");
            }
            try {
                totalBytes = Math.addExact(totalBytes, size);
            } catch (ArithmeticException error) {
                throw CassandraErrors.dataError("CASSANDRA_BATCH_TOO_LARGE",
                    "Cassandra batch byte size overflowed");
            }
            if (totalBytes > limit.maxBytes()) {
                throw CassandraErrors.dataError("CASSANDRA_BATCH_TOO_LARGE",
                    "Cassandra batch exceeds maximum byte limit");
            }
        }
    }

    private void writeRow(CassandraRow row) {
        List<String> columnNames = new ArrayList<>(row.columns().keySet());
        PreparedStatement prepared = statementCache.computeIfAbsent(
            List.copyOf(columnNames),
            cols -> {
                String quotedColumns = cols.stream()
                    .map(CassandraConfig::quoteIdentifier)
                    .collect(Collectors.joining(", "));
                String placeholders = cols.stream()
                    .map(ignored -> "?")
                    .collect(Collectors.joining(", "));
                String cql = "INSERT INTO "
                    + CassandraConfig.quoteIdentifier(settings.keyspace()) + "."
                    + CassandraConfig.quoteIdentifier(table)
                    + " (" + quotedColumns + ") VALUES (" + placeholders + ") USING TTL ?";
                return session.prepare(cql);
            });
        int ttl = row.ttlSeconds() > 0 ? row.ttlSeconds() : settings.defaultTtlSeconds();
        Object[] values = new Object[columnNames.size() + 1];
        for (int i = 0; i < columnNames.size(); i++) {
            values[i] = row.columns().get(columnNames.get(i));
        }
        values[columnNames.size()] = ttl;
        BoundStatement bound = prepared.bind(values)
            .setConsistencyLevel(settings.consistency())
            .setTimeout(settings.timeout());
        session.execute(bound);
    }

    @Override
    public void flush() {
        if (closed) {
            throw CassandraErrors.dataError("CASSANDRA_WRITER_CLOSED",
                "Cassandra writer is closed");
        }
        try {
            session.execute("SELECT release_version FROM system.local").one();
        } catch (RuntimeException error) {
            throw CassandraErrors.translate(error, "flush");
        }
    }

    @Override
    public void cancel() {
        close();
    }

    @Override
    public void close() {
        if (closed) return;
        closed = true;
        session.close();
    }

    public boolean isClosed() {
        return closed;
    }
}
