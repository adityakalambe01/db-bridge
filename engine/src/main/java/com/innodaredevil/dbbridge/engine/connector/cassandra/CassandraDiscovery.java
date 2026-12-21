package com.innodaredevil.dbbridge.engine.connector.cassandra;

import java.util.List;

public record CassandraDiscovery(
    String keyspace,
    List<String> keyspaces,
    List<CassandraTable> tables,
    String consistencyLevel,
    List<String> limitations
) {
    public CassandraDiscovery {
        keyspaces = List.copyOf(keyspaces);
        tables = List.copyOf(tables);
        limitations = List.copyOf(limitations);
    }

    public record CassandraTable(
        String keyspace,
        String name,
        List<CassandraColumn> columns,
        List<String> partitionKeys,
        List<String> clusteringKeys,
        int defaultTtlSeconds
    ) {
        public CassandraTable {
            columns = List.copyOf(columns);
            partitionKeys = List.copyOf(partitionKeys);
            clusteringKeys = List.copyOf(clusteringKeys);
        }
    }

    public record CassandraColumn(
        String name,
        String cqlType,
        boolean partitionKey,
        boolean clusteringKey
    ) {}
}
