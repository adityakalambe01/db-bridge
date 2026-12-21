package com.innodaredevil.dbbridge.engine.connector.nosqlp2.kv;

import java.util.List;
import java.util.Optional;

/**
 * Provider-specific native semantics for NoSQL Phase 2 key-value providers.
 * ScyllaDB KV/Alternator is kept distinct from ScyllaDB wide-column (CQL).
 */
public final class Phase2KeyValueSemantics {
    private static final List<KeyValueProviderSemantics> ALL = List.of(
        new KeyValueProviderSemantics(
            "scylladb-kv", "ScyllaDB (Document/KV API)",
            "Alternator table (distinct from CQL wide-column keyspace)",
            "Partition key + optional sort key attributes",
            "DynamoDB attribute map (S, N, B, BOOL, M, L, SS, NS, BS)",
            "Per-item epoch-second TTL attribute; eventual expiration",
            "Tunable via LWT or read consistency headers",
            "Replicated LSM SSTables with commitlog durability",
            "Paginated Scan with ExclusiveStartKey and Limit (bounded)",
            500,
            "Conditional write / overwrite / reject policy required",
            "Base64 or raw binary attribute B preserved explicitly",
            "DynamoDB JSON typed encoding (never coerce B to UTF-8)",
            "BatchWriteItem returns UnprocessedItems; retry with backoff",
            "software.amazon.awssdk:dynamodb", "2.x", "Apache-2.0",
            "Docker image scylladb/scylla with --alternator-port=8000", 8000,
            List.of("endpoint", "table", "region", "secretReference")),
        new KeyValueProviderSemantics(
            "aerospike", "Aerospike",
            "namespace / set / digest-key",
            "String, Integer, or Byte[] key hashed to RIPEMD-160 digest",
            "Typed bins (String, Integer, Double, Blob, List, Map, HLL, GeoJSON)",
            "Per-record generation & TTL; zero/negative default depends on namespace",
            "AP (default) or Strong Consistency (SC) per namespace",
            "SSD/device persistence or in-memory with persistence file",
            "Partition-aware Query/Scan cursor with maxRecords bound",
            1000,
            "WritePolicy.recordExistsAction (UPDATE/REPLACE/CREATE_ONLY)",
            "Native Blob bin preserved without UTF-8 coercion",
            "Preserve bin types; flag unsupported GeoJSON/HLL explicitly",
            "BatchWrite returns per-record ResultCode; partial failures possible",
            "com.aerospike:aerospike-client", "8.x", "Apache-2.0",
            "Docker image aerospike/aerospike-server", 3000,
            List.of("hosts", "port", "namespace", "set", "tls", "secretReference")),
        new KeyValueProviderSemantics(
            "riak", "Riak KV",
            "bucket-type / bucket / key",
            "UTF-8 or raw byte key within bucket-type/bucket",
            "Opaque byte payload with Content-Type and optional CRDT/vector clock",
            "No universal per-key TTL in OSS Riak KV; Bitcask expiry is global",
            "Eventual consistency (R/W/PR/PW/N quorum parameters)",
            "Bitcask or LevelDB backend per bucket-type",
            "Secondary index (2i) or chunked key-list cursor (never unbounded listKeys)",
            500,
            "Vector-clock/sibling resolution policy required (allow_mult)",
            "Raw binary with preserved Content-Type metadata",
            "Keep CRDT datatypes distinct from raw blobs",
            "Per-key HTTP/PB error code; checkpoint after each batch",
            "com.basho.riak:riak-client", "2.1.x", "Apache-2.0",
            "Docker image basho/riak-kv", 8087,
            List.of("hosts", "port", "bucketType", "quorum", "tls")),
        new KeyValueProviderSemantics(
            "leveldb", "LevelDB",
            "Single embedded directory (no native namespaces; use key prefixes)",
            "Arbitrary sorted byte array",
            "Arbitrary byte array",
            "No native TTL; require explicit ttl_loss_policy when migrating from TTL sources",
            "Single-process embedded snapshot consistency",
            "Local LSM-tree SSTables + WAL under allowedRoot",
            "Bounded lexicographical iterator range scan (seek + limit)",
            2000,
            "Overwrite vs reject existing key check before WriteBatch",
            "Raw bytes only; no implicit UTF-8 decoding",
            "Operator-declared value serializer (raw/json/protobuf)",
            "Atomic WriteBatch per chunk; restart resumes from last key cursor",
            "org.iq80.leveldb / JNI wrapper", "0.12.x", "BSD-3-Clause",
            "Local temp directory inside configured allowedRoot", 0,
            List.of("directoryPath", "createIfMissing", "keyPrefix")),
        new KeyValueProviderSemantics(
            "rocksdb", "RocksDB",
            "Column families within embedded directory",
            "Arbitrary sorted byte array per column family",
            "Arbitrary byte array per column family",
            "Optional TTL compaction DB; no guaranteed exact-second expiry",
            "Single-process snapshot / TransactionDB isolation",
            "Local LSM-tree SSTables + WAL under allowedRoot",
            "Bounded iterator range scan per column family",
            2000,
            "Overwrite vs reject key check per column family",
            "Raw bytes preserved per column family",
            "Column-family metadata mapped explicitly; no implicit UTF-8",
            "Atomic WriteBatch per chunk; checkpoint last key + column family",
            "org.rocksdb:rocksdbjni", "9.x", "Apache-2.0",
            "Local temp directory inside configured allowedRoot", 0,
            List.of("directoryPath", "columnFamilies", "createIfMissing")),
        new KeyValueProviderSemantics(
            "berkeleydb", "Berkeley DB",
            "Environment directory / named databases",
            "DatabaseEntry byte array (B-tree or Hash)",
            "DatabaseEntry byte array",
            "No native per-key TTL; explicit ttl_loss_policy required",
            "Transactional ACID (JE) within single environment",
            "Local append-only log files under allowedRoot",
            "Bounded Cursor scan (nextNoDup/range + maxBatch)",
            1000,
            "putNoOverwrite vs overwrite policy",
            "Raw byte arrays preserved without coercion",
            "Custom binding/serialization must be declared explicitly",
            "Transaction rollback per batch; license clearance required before bundling",
            "com.sleepycat:je", "18.x", "AGPL-3.0 / Commercial",
            "Manual vendor/license-reviewed environment (not bundled by default)", 0,
            List.of("environmentPath", "databaseName", "licenseAcknowledged"))
    );

    private Phase2KeyValueSemantics() {}

    public static List<KeyValueProviderSemantics> all() {
        return ALL;
    }

    public static Optional<KeyValueProviderSemantics> findById(String profileId) {
        if (profileId == null || profileId.isBlank()) {
            return Optional.empty();
        }
        return ALL.stream().filter(p -> p.profileId().equalsIgnoreCase(profileId)).findFirst();
    }
}
