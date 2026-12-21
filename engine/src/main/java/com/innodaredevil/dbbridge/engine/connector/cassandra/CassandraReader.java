package com.innodaredevil.dbbridge.engine.connector.cassandra;

import com.datastax.oss.driver.api.core.CqlSession;
import com.datastax.oss.driver.api.core.cql.ColumnDefinition;
import com.datastax.oss.driver.api.core.cql.ResultSet;
import com.datastax.oss.driver.api.core.cql.Row;
import com.datastax.oss.driver.api.core.cql.SimpleStatement;
import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public final class CassandraReader
    implements ConnectorLifecycle.BoundedReader<CassandraRow> {
    private final CqlSession session;
    private final SimpleStatement statement;
    private ResultSet resultSet;
    private Iterator<Row> iterator;
    private ByteBuffer pagingState;
    private CassandraRow pendingRow;
    private boolean closed;

    CassandraReader(
        ConnectorConfig config, Function<String, String> secretResolver,
        String table, ByteBuffer initialPagingState
    ) {
        CassandraConfig.Settings settings = CassandraConfig.parse(config, secretResolver);
        String targetTable = table == null || table.isBlank() ? settings.table() : table.trim();
        if (targetTable == null || targetTable.isBlank()) {
            throw CassandraConfig.configuration("Cassandra table is required for reads");
        }
        if (!settings.allowFullScan()) {
            throw CassandraConfig.configuration(
                "Cassandra full table scan is blocked unless allowFullScan=true");
        }
        String cql = "SELECT * FROM "
            + CassandraConfig.quoteIdentifier(settings.keyspace()) + "."
            + CassandraConfig.quoteIdentifier(targetTable);
        this.statement = SimpleStatement.builder(cql)
            .setPageSize(settings.pageSize())
            .setConsistencyLevel(settings.consistency())
            .setTimeout(settings.timeout())
            .setPagingState(initialPagingState)
            .build();
        this.session = CassandraConfig.openSession(settings);
    }

    @Override
    public List<CassandraRow> readBatch(ConnectorLifecycle.BatchLimit limit) {
        if (closed) {
            throw CassandraErrors.dataError("CASSANDRA_READER_CLOSED",
                "Cassandra reader is closed");
        }
        if (limit == null) {
            throw CassandraErrors.dataError("CASSANDRA_NULL_BATCH_LIMIT",
                "Batch limit is required");
        }
        List<CassandraRow> batch = new ArrayList<>();
        int totalBytes = 0;
        try {
            if (iterator == null) {
                this.resultSet = session.execute(statement);
                this.iterator = resultSet.iterator();
                this.pagingState = resultSet.getExecutionInfo().getPagingState();
            }
            while (batch.size() < limit.maxRecords()) {
                CassandraRow row = pendingRow;
                if (row != null) {
                    pendingRow = null;
                } else {
                    if (!iterator.hasNext()) break;
                    row = toRow(iterator.next());
                    if (resultSet.getAvailableWithoutFetching() == 0) {
                        pagingState = resultSet.getExecutionInfo().getPagingState();
                    }
                }
                int size = row.serializedSize();
                if (size > limit.maxBytes()) {
                    throw CassandraErrors.dataError("CASSANDRA_RECORD_TOO_LARGE",
                        "Cassandra row exceeds batch byte limit");
                }
                if (size > limit.maxBytes() - totalBytes) {
                    pendingRow = row;
                    break;
                }
                totalBytes = Math.addExact(totalBytes, size);
                batch.add(row);
            }
            return List.copyOf(batch);
        } catch (ConnectorException error) {
            throw error;
        } catch (ArithmeticException error) {
            throw CassandraErrors.dataError("CASSANDRA_BATCH_TOO_LARGE",
                "Batch byte size overflowed");
        } catch (RuntimeException error) {
            close();
            throw CassandraErrors.translate(error, "bounded read");
        }
    }

    public ByteBuffer pagingState() {
        return pagingState == null ? null : pagingState.asReadOnlyBuffer();
    }

    private static CassandraRow toRow(Row row) {
        Map<String, Object> columns = new LinkedHashMap<>();
        for (ColumnDefinition def : row.getColumnDefinitions()) {
            String name = def.getName().asInternal();
            columns.put(name, row.getObject(name));
        }
        return new CassandraRow(columns, 0);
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
