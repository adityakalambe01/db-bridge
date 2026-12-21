package com.innodaredevil.dbbridge.engine.connector.couchdb;

import java.util.List;

public record CouchDbDiscovery(
    List<String> databases,
    String database,
    long docCount,
    String updateSeq,
    String attachmentPolicy,
    String revisionPolicy,
    String conflictPolicy,
    List<String> limitations
) {
    public CouchDbDiscovery {
        databases = List.copyOf(databases);
        limitations = List.copyOf(limitations);
    }
}
