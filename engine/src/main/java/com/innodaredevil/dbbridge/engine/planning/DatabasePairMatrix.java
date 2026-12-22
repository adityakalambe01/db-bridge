package com.innodaredevil.dbbridge.engine.planning;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Authoritative database-pair implementation matrix (MIG-05).
 * Only pairs with verified connector capabilities and end-to-end migration
 * test evidence are marked supported; UI and CLI default to {@link #supportedOnly()}.
 */
public final class DatabasePairMatrix {
    private DatabasePairMatrix() {}

    public enum PairDirection {
        SQL_TO_SQL,
        SQL_TO_NOSQL,
        NOSQL_TO_SQL,
        NOSQL_TO_NOSQL
    }

    public enum PairMatrixStatus {
        SUPPORTED,
        SUPPORTED_WITH_POLICIES,
        PENDING_INTEGRATION,
        UNSUPPORTED
    }

    public record DatabasePairEntry(
        String sourceId,
        String targetId,
        PairDirection direction,
        PairMatrixStatus status,
        String evidenceTestPath,
        List<String> requiredPolicies,
        String notes
    ) {
        public boolean isSupported() {
            return status == PairMatrixStatus.SUPPORTED
                || status == PairMatrixStatus.SUPPORTED_WITH_POLICIES;
        }
    }

    private static final String SQL_PAIR_IT =
        "src/test/java/com/innodaredevil/dbbridge/engine/execution/SqlPairIntegrationTest.java";
    private static final String MO_TO_SQL_IT =
        "src/test/java/com/innodaredevil/dbbridge/engine/nosql2sql/MongoToSqlPairIntegrationTest.java";

    private static final List<DatabasePairEntry> ENTRIES = List.of(
        // Initial SQL -> SQL (6 directed pairs)
        sqlPair("postgresql", "mysql", SQL_PAIR_IT, "PG -> MY verified with Docker containers"),
        sqlPair("mysql", "postgresql", SQL_PAIR_IT, "MY -> PG verified with Docker containers"),
        sqlPair("postgresql", "sqlite", SQL_PAIR_IT, "PG -> SQ verified with Docker + SQLite"),
        sqlPair("sqlite", "postgresql", SQL_PAIR_IT, "SQ -> PG verified with SQLite + Docker"),
        sqlPair("mysql", "sqlite", SQL_PAIR_IT, "MY -> SQ verified with Docker + SQLite"),
        sqlPair("sqlite", "mysql", SQL_PAIR_IT, "SQ -> MY verified with SQLite + Docker"),

        // Initial SQL -> NoSQL (3 directed pairs)
        new DatabasePairEntry(
            "postgresql", "mongodb", PairDirection.SQL_TO_NOSQL, PairMatrixStatus.SUPPORTED_WITH_POLICIES,
            "src/test/java/com/innodaredevil/dbbridge/engine/sql2nosql/PostgreSqlToMongoDbIntegrationTest.java",
            List.of("table_to_collection_map", "relationship_strategy"),
            "PG -> MO verified with explicit collection mapping and idempotent retry"),
        new DatabasePairEntry(
            "mysql", "mongodb", PairDirection.SQL_TO_NOSQL, PairMatrixStatus.SUPPORTED_WITH_POLICIES,
            "src/test/java/com/innodaredevil/dbbridge/engine/sql2nosql/MySqlToMongoDbIntegrationTest.java",
            List.of("table_to_collection_map", "relationship_strategy"),
            "MY -> MO verified with explicit collection mapping and idempotent retry"),
        new DatabasePairEntry(
            "sqlite", "mongodb", PairDirection.SQL_TO_NOSQL, PairMatrixStatus.SUPPORTED_WITH_POLICIES,
            "src/test/java/com/innodaredevil/dbbridge/engine/sql2nosql/SqliteToMongoDbIntegrationTest.java",
            List.of("table_to_collection_map", "relationship_strategy"),
            "SQ -> MO verified with explicit collection mapping and idempotent retry"),

        // Initial NoSQL -> SQL (3 directed pairs)
        new DatabasePairEntry(
            "mongodb", "postgresql", PairDirection.NOSQL_TO_SQL, PairMatrixStatus.SUPPORTED_WITH_POLICIES,
            MO_TO_SQL_IT,
            List.of("normalization_strategy", "unknown_field_policy"),
            "MO -> PG verified with heterogeneous docs, Decimal128, and overflow JSON column"),
        new DatabasePairEntry(
            "mongodb", "mysql", PairDirection.NOSQL_TO_SQL, PairMatrixStatus.SUPPORTED_WITH_POLICIES,
            MO_TO_SQL_IT,
            List.of("normalization_strategy", "unknown_field_policy"),
            "MO -> MY verified with heterogeneous docs and quarantine unseen-field policy"),
        new DatabasePairEntry(
            "mongodb", "sqlite", PairDirection.NOSQL_TO_SQL, PairMatrixStatus.SUPPORTED_WITH_POLICIES,
            MO_TO_SQL_IT,
            List.of("normalization_strategy", "unknown_field_policy"),
            "MO -> SQ verified with heterogeneous docs and overflow JSON column"),

        // Initial NoSQL -> NoSQL (1 directed pair)
        new DatabasePairEntry(
            "mongodb", "mongodb", PairDirection.NOSQL_TO_NOSQL, PairMatrixStatus.SUPPORTED_WITH_POLICIES,
            "src/test/java/com/innodaredevil/dbbridge/engine/nosql2nosql/MongoToMongoIntegrationTest.java",
            List.of("collision_policy"),
            "MO -> MO verified across separate MongoDB instances with commit-only checkpoints"),

        // Expanded verified pairs
        sqlPair("h2", "h2",
            "src/test/java/com/innodaredevil/dbbridge/engine/connector/h2/H2ConnectorIntegrationTest.java",
            "H2 -> H2 embedded SQL pair verified"),
        new DatabasePairEntry(
            "mongodb", "redis", PairDirection.NOSQL_TO_NOSQL, PairMatrixStatus.SUPPORTED_WITH_POLICIES,
            "src/test/java/com/innodaredevil/dbbridge/engine/nosql2nosql/MongoToRedisIntegrationTest.java",
            List.of("key_encoding", "ttl_policy", "collision_policy"),
            "MO -> RD verified with explicit key-value and TTL policies"),

        // Expanded pending pairs (excluded from supportedOnly until live integration suite passes)
        pending("mariadb", "postgresql", PairDirection.SQL_TO_SQL, List.of(),
            "Provider contract tests pass; live cross-container pair suite pending"),
        pending("sqlserver", "postgresql", PairDirection.SQL_TO_SQL, List.of(),
            "Provider contract tests pass; live cross-container pair suite pending"),
        pending("redis", "postgresql", PairDirection.NOSQL_TO_SQL,
            List.of("key_pattern", "ttl_policy", "payload_decoding", "normalization_strategy"),
            "Requires documented Redis key-pattern, TTL, and payload decoding policy"),
        pending("postgresql", "redis", PairDirection.SQL_TO_NOSQL,
            List.of("key_namespace", "key_encoding", "value_shape", "collision_policy"),
            "Requires explicit SQL-to-KV key schema and collision/TTL policy"),
        pending("cassandra", "postgresql", PairDirection.NOSQL_TO_SQL,
            List.of("partition_aware_extraction", "query_limits", "normalization_strategy"),
            "Requires partition-aware extraction and query limits"),
        pending("couchdb", "postgresql", PairDirection.NOSQL_TO_SQL,
            List.of("revision_policy", "attachment_policy", "normalization_strategy"),
            "Requires revision and attachment handling policy")
    );

    private static DatabasePairEntry sqlPair(String sourceId, String targetId, String testPath, String notes) {
        return new DatabasePairEntry(
            sourceId, targetId, PairDirection.SQL_TO_SQL, PairMatrixStatus.SUPPORTED,
            testPath, List.of(), notes);
    }

    private static DatabasePairEntry pending(
        String sourceId, String targetId, PairDirection direction, List<String> policies, String notes
    ) {
        return new DatabasePairEntry(
            sourceId, targetId, direction, PairMatrixStatus.PENDING_INTEGRATION,
            "", policies, notes);
    }

    public static List<DatabasePairEntry> all() {
        return ENTRIES;
    }

    public static List<DatabasePairEntry> supportedOnly() {
        return ENTRIES.stream().filter(DatabasePairEntry::isSupported).toList();
    }

    public static List<DatabasePairEntry> byDirection(PairDirection direction, boolean supportedOnly) {
        return ENTRIES.stream()
            .filter(e -> e.direction() == direction)
            .filter(e -> !supportedOnly || e.isSupported())
            .toList();
    }

    public static Optional<DatabasePairEntry> find(String sourceId, String targetId) {
        if (sourceId == null || targetId == null || sourceId.isBlank() || targetId.isBlank()) {
            return Optional.empty();
        }
        String src = sourceId.trim().toLowerCase(Locale.ROOT);
        String dst = targetId.trim().toLowerCase(Locale.ROOT);
        return ENTRIES.stream()
            .filter(e -> e.sourceId().equals(src) && e.targetId().equals(dst))
            .findFirst();
    }
}
