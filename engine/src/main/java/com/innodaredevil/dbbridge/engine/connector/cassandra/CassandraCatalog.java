package com.innodaredevil.dbbridge.engine.connector.cassandra;

import com.datastax.oss.driver.api.core.CqlSession;
import com.datastax.oss.driver.api.core.metadata.schema.ColumnMetadata;
import com.datastax.oss.driver.api.core.metadata.schema.KeyspaceMetadata;
import com.datastax.oss.driver.api.core.metadata.schema.TableMetadata;
import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

final class CassandraCatalog {
    static final List<String> LIMITATIONS = List.of(
        "Full table scans are blocked unless allowFullScan=true; partition-scoped queries are preferred.",
        "Paging state markers are opaque driver cursors and may be invalidated by schema or topology changes.",
        "Default consistency level applies per read/write; multi-partition ACID transactions are not supported.",
        "Relational DDL and secondary index creation are not advertised.");

    private CassandraCatalog() {}

    static void testConnection(
        ConnectorConfig config, Function<String, String> secretResolver
    ) {
        CassandraConfig.Settings settings = CassandraConfig.parse(config, secretResolver);
        try (CqlSession session = CassandraConfig.openSession(settings)) {
            session.execute("SELECT release_version FROM system.local").one();
        } catch (RuntimeException error) {
            throw CassandraErrors.translate(error, "connection test");
        }
    }

    static CassandraDiscovery discover(
        ConnectorConfig config, Function<String, String> secretResolver
    ) {
        CassandraConfig.Settings settings = CassandraConfig.parse(config, secretResolver);
        try (CqlSession session = CassandraConfig.openSession(settings)) {
            List<String> keyspaces = session.getMetadata().getKeyspaces().keySet().stream()
                .map(id -> id.asInternal())
                .sorted()
                .toList();
            Optional<KeyspaceMetadata> target =
                session.getMetadata().getKeyspace(settings.keyspace());
            if (target.isEmpty()) {
                throw CassandraErrors.dataError("CASSANDRA_KEYSPACE_NOT_FOUND",
                    "Configured Cassandra keyspace was not found");
            }
            List<CassandraDiscovery.CassandraTable> tables = new ArrayList<>();
            for (TableMetadata table : target.get().getTables().values()) {
                List<String> partitionKeys = table.getPartitionKey().stream()
                    .map(col -> col.getName().asInternal()).toList();
                List<String> clusteringKeys = table.getClusteringColumns().keySet().stream()
                    .map(col -> col.getName().asInternal()).toList();
                List<CassandraDiscovery.CassandraColumn> columns = new ArrayList<>();
                for (ColumnMetadata col : table.getColumns().values()) {
                    String name = col.getName().asInternal();
                    columns.add(new CassandraDiscovery.CassandraColumn(
                        name,
                        col.getType().asCql(false, true),
                        partitionKeys.contains(name),
                        clusteringKeys.contains(name)));
                }
                int defaultTtl = table.getOptions().get("default_time_to_live") instanceof Number n
                    ? n.intValue() : 0;
                tables.add(new CassandraDiscovery.CassandraTable(
                    settings.keyspace(),
                    table.getName().asInternal(),
                    columns,
                    partitionKeys,
                    clusteringKeys,
                    defaultTtl));
            }
            return new CassandraDiscovery(
                settings.keyspace(), keyspaces, tables,
                settings.consistency().name(), LIMITATIONS);
        } catch (RuntimeException error) {
            throw CassandraErrors.translate(error, "discovery");
        }
    }
}
