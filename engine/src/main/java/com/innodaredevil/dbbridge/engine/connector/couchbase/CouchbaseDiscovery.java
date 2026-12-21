package com.innodaredevil.dbbridge.engine.connector.couchbase;

import java.util.List;

public record CouchbaseDiscovery(
    String bucket,
    String scope,
    String collection,
    List<CouchbaseScope> scopes,
    List<String> limitations
) {
    public CouchbaseDiscovery {
        scopes = List.copyOf(scopes);
        limitations = List.copyOf(limitations);
    }

    public record CouchbaseScope(String name, List<String> collections) {
        public CouchbaseScope {
            collections = List.copyOf(collections);
        }
    }
}
