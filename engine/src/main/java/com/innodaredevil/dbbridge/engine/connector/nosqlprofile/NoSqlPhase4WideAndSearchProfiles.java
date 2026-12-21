package com.innodaredevil.dbbridge.engine.connector.nosqlprofile;

import static com.innodaredevil.dbbridge.engine.connector.ConnectorFamily.SEARCH;
import static com.innodaredevil.dbbridge.engine.connector.ConnectorFamily.WIDE_COLUMN;
import static com.innodaredevil.dbbridge.engine.connector.nosqlprofile.NoSqlModelProfile.TestAccess.CLOUD_EMULATOR_OR_ACCOUNT;
import static com.innodaredevil.dbbridge.engine.connector.nosqlprofile.NoSqlModelProfile.TestAccess.DOCKER_OPEN_SOURCE;
import static com.innodaredevil.dbbridge.engine.connector.nosqlprofile.NoSqlModelProfile.TestAccess.EVALUATION_ONLY;

import com.innodaredevil.dbbridge.engine.connector.nosqlprofile.NoSqlModelProfile.TestAccess;
import java.util.List;

/**
 * NoSQL Phases 4–5 profiles: wide-column/distributed stores and search/analytics engines.
 */
final class NoSqlPhase4WideAndSearchProfiles {
    private static final String PHASE_WIDE = "NOSQL-P4";
    private static final String PHASE_SEARCH = "NOSQL-P5";

    private NoSqlPhase4WideAndSearchProfiles() {}

    static List<NoSqlModelProfile> entries() {
        return List.of(
            // Phase 4 — Wide-column & distributed
            wide("hbase", "Apache HBase", DOCKER_OPEN_SOURCE, "hbase-rpc", true, true,
                "Row-key, column-family, and cell-version timestamps require explicit mapping",
                "Apache-2.0", List.of("Avoid unrestricted full table scans")),
            wide("bigtable", "Google Bigtable", CLOUD_EMULATOR_OR_ACCOUNT, "bigtable-grpc", true, true,
                "Garbage collection policies and cell timestamps govern version retention",
                "Apache-2.0", List.of("Emulator or GCP account required")),
            wide("accumulo", "Apache Accumulo", DOCKER_OPEN_SOURCE, "accumulo-rpc", false, true,
                "Cell-level visibility labels must never be stripped silently",
                "Apache-2.0", List.of("Requires visibility-label handling policy")),
            wide("scylladb-wide", "ScyllaDB (Wide-Column)", DOCKER_OPEN_SOURCE, "cql-native", true, true,
                "Wide-column CQL profile kept separate from ScyllaDB Alternator/KV profile",
                "Apache-2.0", List.of("Partition/clustering keys govern paging state")),
            wide("kudu", "Apache Kudu", DOCKER_OPEN_SOURCE, "kudu-rpc", false, true,
                "Typed columnar tablet model with partition/hash/range schemes",
                "Apache-2.0", List.of("Limited arbitrary column mutation semantics")),
            new NoSqlModelProfile(
                "apache-ozone", "Apache Ozone", PHASE_WIDE, WIDE_COLUMN, EVALUATION_ONLY, "object-store-eval",
                false, false, false, false, false, false,
                "Object/storage system; evaluate technical applicability before database connector work",
                "Apache-2.0",
                List.of("Not a general database connector; evaluation only"),
                List.of("scope_evaluation_approval")),

            // Phase 5 — Search & analytics
            search("elasticsearch", "Elasticsearch", DOCKER_OPEN_SOURCE, "es-rest",
                "Source documents and derived index mappings/analyzers/aliases must be separated",
                "ELv2 / AGPLv3 (client Apache-2.0)",
                List.of("Use PIT/search_after for bounded paging", "Alias cutover safety required")),
            search("opensearch", "OpenSearch", DOCKER_OPEN_SOURCE, "opensearch-rest",
                "Test independently from Elasticsearch for plugin/analyzer drift",
                "Apache-2.0",
                List.of("Mappings and index settings require explicit policy")),
            search("solr", "Apache Solr", DOCKER_OPEN_SOURCE, "solrj-http",
                "schema.xml/configset fields determine indexing vs stored payload",
                "Apache-2.0",
                List.of("Unstored fields cannot be reconstructed from index")),
            search("vespa", "Vespa", DOCKER_OPEN_SOURCE, "vespa-http",
                "Document schemas and ranking profiles are independent of raw JSON copy",
                "Apache-2.0",
                List.of("Hybrid vector/lexical schemas require explicit profile")),
            search("meilisearch", "Meilisearch", DOCKER_OPEN_SOURCE, "meilisearch-rest",
                "Filterable/sortable/searchable attributes govern query parity",
                "MIT",
                List.of("Primary key and task queue errors require polling")),
            search("typesense", "Typesense", DOCKER_OPEN_SOURCE, "typesense-rest",
                "Collection schema and facet settings must be recreated explicitly",
                "GPL-3.0 (client Apache-2.0)",
                List.of("Bulk import returns per-document error lines")),
            search("manticore", "Manticore Search", DOCKER_OPEN_SOURCE, "manticore-http-sql",
                "Real-time index settings and morphology/tokenizers must be preserved",
                "GPL-2.0",
                List.of("Plain vs RT tables behave differently")),
            search("druid-search", "Apache Druid (Search/Analytics)", DOCKER_OPEN_SOURCE, "druid-ingestion",
                "Coordinated separately from Druid SQL profile; immutable segments",
                "Apache-2.0",
                List.of("Ingestion spec drives rollover and retention")),
            search("pinot-search", "Apache Pinot (Search/Analytics)", DOCKER_OPEN_SOURCE, "pinot-ingestion",
                "Coordinated separately from Pinot SQL profile; real-time/offline tables",
                "Apache-2.0",
                List.of("Segment/index config required for query parity")),
            search("clickhouse-search", "ClickHouse (Search/Analytics)", DOCKER_OPEN_SOURCE, "clickhouse-http",
                "Coordinated separately from ClickHouse SQL profile; inverted/skip indexes",
                "Apache-2.0",
                List.of("Derived skip indexes must be recreated explicitly"))
        );
    }

    private static NoSqlModelProfile wide(
        String id, String name, TestAccess access, String api,
        boolean ttl, boolean partitionKey, String caveat, String license, List<String> limits
    ) {
        return new NoSqlModelProfile(
            id, name, PHASE_WIDE, WIDE_COLUMN, access, api,
            ttl, true, true, partitionKey, false, false,
            caveat, license, limits,
            List.of("partition_scan_policy"));
    }

    private static NoSqlModelProfile search(
        String id, String name, TestAccess access, String api,
        String caveat, String license, List<String> limits
    ) {
        return new NoSqlModelProfile(
            id, name, PHASE_SEARCH, SEARCH, access, api,
            false, true, true, false, true, false,
            caveat, license, limits,
            List.of("reindex_and_analyzer_policy"));
    }
}
