package com.innodaredevil.dbbridge.engine.connector.nosqlp345.search;

import java.util.List;
import java.util.Optional;

/**
 * Provider-specific native semantics for NoSQL Phase 5 search and analytics databases.
 */
public final class Phase5SearchSemantics {
    private static final List<SearchProviderSemantics> ALL = List.of(
        new SearchProviderSemantics("elasticsearch", "Elasticsearch",
            "Mappings, analyzers, settings, _source", "PIT + search_after", true, false, null,
            "co.elastic.clients:elasticsearch-java", "8.x", "ELv2 / Apache-2.0 client",
            "Docker image docker.elastic.co/elasticsearch/elasticsearch:8"),
        new SearchProviderSemantics("opensearch", "OpenSearch",
            "Mappings, analyzers, plugins, _source", "PIT + search_after", true, false, null,
            "org.opensearch.client:opensearch-java", "2.x", "Apache-2.0",
            "Docker image opensearchproject/opensearch:2"),
        new SearchProviderSemantics("solr", "Apache Solr",
            "schema.xml / managed-schema + configset", "cursorMark deep paging", true, false, null,
            "org.apache.solr:solr-solrj", "9.x", "Apache-2.0",
            "Docker image solr:9"),
        new SearchProviderSemantics("vespa", "Vespa",
            ".sd document schema + ranking profiles", "Continuation token / visit API", false, false, null,
            "Vespa Document v1 HTTP", "8.x", "Apache-2.0",
            "Docker image vespaengine/vespa"),
        new SearchProviderSemantics("meilisearch", "Meilisearch",
            "Filterable/sortable/searchable attributes", "offset/limit with bounded batch", true, true, null,
            "com.meilisearch.sdk:meilisearch-java", "0.14.x", "MIT",
            "Docker image getmeili/meilisearch"),
        new SearchProviderSemantics("typesense", "Typesense",
            "Collection schema + facet settings", "page/per_page or export stream", true, true, null,
            "org.typesense:typesense-java", "0.2.x", "GPL-3.0 / Apache-2.0 client",
            "Docker image typesense/typesense"),
        new SearchProviderSemantics("manticore", "Manticore Search",
            "RT/plain table schema + morphology", "keyset id > last_id + limit", false, false, null,
            "HTTP JSON / SQL endpoint", "6.x", "GPL-2.0",
            "Docker image manticoresearch/manticore"),
        new SearchProviderSemantics("druid-search", "Apache Druid (Search/Analytics)",
            "Ingestion spec + immutable segments", "Time-window scan/SQL", false, false, "druid",
            "HTTP ingestion / SQL API", "30.x", "Apache-2.0",
            "Docker compose Apache Druid"),
        new SearchProviderSemantics("pinot-search", "Apache Pinot (Search/Analytics)",
            "Table config + schema + index types", "Broker query with limit/offset", false, false, "pinot",
            "Pinot controller/broker HTTP", "1.x", "Apache-2.0",
            "Docker image apachepinot/pinot"),
        new SearchProviderSemantics("clickhouse-search", "ClickHouse (Search/Analytics)",
            "MergeTree + inverted/skip indexes", "Keyset ORDER BY + LIMIT", false, true, "clickhouse",
            "com.clickhouse:clickhouse-http-client", "0.7.x", "Apache-2.0",
            "Docker image clickhouse/clickhouse-server")
    );

    private Phase5SearchSemantics() {}

    public static List<SearchProviderSemantics> all() {
        return ALL;
    }

    public static Optional<SearchProviderSemantics> findById(String profileId) {
        if (profileId == null || profileId.isBlank()) {
            return Optional.empty();
        }
        return ALL.stream().filter(p -> p.profileId().equalsIgnoreCase(profileId)).findFirst();
    }
}
