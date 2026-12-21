package com.innodaredevil.dbbridge.engine.connector.couchdb;

import com.fasterxml.jackson.databind.JsonNode;
import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import java.net.http.HttpClient;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

final class CouchDbCatalog {
    static final List<String> LIMITATIONS = List.of(
        "Pagination uses _all_docs keyset cursors (startkey_docid + skip=1); concurrent deletes/inserts may shift pages.",
        "Binary attachment bodies are not streamed; attachmentPolicy controls omission or stub metadata retention.",
        "Document updates and conflicts use _bulk_docs with explicit per-document error reporting.",
        "Relational DDL, indexes, and multi-document ACID transactions are not supported.");

    private CouchDbCatalog() {}

    static void testConnection(
        ConnectorConfig config, Function<String, String> secretResolver
    ) {
        CouchDbConfig.Settings settings = CouchDbConfig.parse(config, secretResolver);
        try (HttpClient client = CouchDbConfig.createClient(settings)) {
            CouchDbHttp http = new CouchDbHttp(client, settings);
            http.getJson("/_up", "connection test");
            if (settings.authHeader() != null) {
                String encodedDb = CouchDbHttp.encodePathSegment(settings.database());
                http.getJson("/" + encodedDb, "authenticated connection test");
            }
        }
    }

    static CouchDbDiscovery discover(
        ConnectorConfig config, Function<String, String> secretResolver
    ) {
        CouchDbConfig.Settings settings = CouchDbConfig.parse(config, secretResolver);
        try (HttpClient client = CouchDbConfig.createClient(settings)) {
            CouchDbHttp http = new CouchDbHttp(client, settings);
            List<String> databases = new ArrayList<>();
            try {
                JsonNode allDbsNode = http.getJson("/_all_dbs", "database listing");
                if (allDbsNode.isArray()) {
                    for (JsonNode db : allDbsNode) {
                        if (db.isTextual()) databases.add(db.asText());
                    }
                }
            } catch (com.innodaredevil.dbbridge.engine.connector.ConnectorException error) {
                if (error.category()
                    == com.innodaredevil.dbbridge.engine.connector.ConnectorException.ErrorCategory.AUTHORIZATION) {
                    databases.add(settings.database());
                } else {
                    throw error;
                }
            }
            String encodedDb = CouchDbHttp.encodePathSegment(settings.database());
            JsonNode dbInfo = http.getJson("/" + encodedDb, "database inspection");
            long docCount = dbInfo.path("doc_count").asLong(0L);
            String updateSeq = dbInfo.path("update_seq").asText("");
            return new CouchDbDiscovery(
                databases,
                settings.database(),
                docCount,
                updateSeq,
                settings.attachmentPolicy().name(),
                settings.revisionPolicy().name(),
                settings.conflictPolicy().name(),
                LIMITATIONS);
        }
    }
}
