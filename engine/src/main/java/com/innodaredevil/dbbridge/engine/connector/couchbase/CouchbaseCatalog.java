package com.innodaredevil.dbbridge.engine.connector.couchbase;

import com.couchbase.client.java.Bucket;
import com.couchbase.client.java.manager.collection.CollectionSpec;
import com.couchbase.client.java.manager.collection.ScopeSpec;
import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

final class CouchbaseCatalog {
    static final List<String> LIMITATIONS = List.of(
        "SQL++ DDL, secondary index creation, and distributed ACID transactions are not advertised.",
        "Bounded query pagination uses SQL++ LIMIT/OFFSET (requires a primary index on the target collection); concurrent mutations may shift rows between pages.",
        "No durable checkpointing is advertised; resume requires caller-managed idempotency.",
        "Writes use per-document KV upsert or insert with explicit conflict/error counting.");

    private CouchbaseCatalog() {}

    static void testConnection(
        ConnectorConfig config, Function<String, String> secretResolver
    ) {
        CouchbaseConfig.Settings settings = CouchbaseConfig.parse(config, secretResolver);
        try (CouchbaseConfig.ClusterSession session = CouchbaseConfig.openCluster(settings)) {
            session.cluster().waitUntilReady(settings.timeout());
            Bucket bucket = session.cluster().bucket(settings.bucket());
            bucket.waitUntilReady(settings.timeout());
        } catch (RuntimeException error) {
            throw CouchbaseErrors.translate(error, "connection test");
        }
    }

    static CouchbaseDiscovery discover(
        ConnectorConfig config, Function<String, String> secretResolver
    ) {
        CouchbaseConfig.Settings settings = CouchbaseConfig.parse(config, secretResolver);
        try (CouchbaseConfig.ClusterSession session = CouchbaseConfig.openCluster(settings)) {
            Bucket bucket = session.cluster().bucket(settings.bucket());
            bucket.waitUntilReady(settings.timeout());
            List<CouchbaseDiscovery.CouchbaseScope> scopes = new ArrayList<>();
            for (ScopeSpec scope : bucket.collections().getAllScopes()) {
                List<String> collections = scope.collections().stream()
                    .map(CollectionSpec::name)
                    .sorted()
                    .toList();
                scopes.add(new CouchbaseDiscovery.CouchbaseScope(scope.name(), collections));
            }
            return new CouchbaseDiscovery(
                settings.bucket(), settings.scope(), settings.collection(),
                scopes, LIMITATIONS);
        } catch (RuntimeException error) {
            throw CouchbaseErrors.translate(error, "discovery");
        }
    }
}
