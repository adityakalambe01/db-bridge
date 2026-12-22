package com.innodaredevil.dbbridge.connection;

import java.time.Instant;
import java.util.Map;

public final class ConnectionDtos {
    private ConnectionDtos() {
    }

    public record WriteRequest(
        String name,
        String connectorId,
        String uri,
        Map<String, String> options,
        String secretReference,
        String password,
        Integer timeoutSeconds
    ) {
    }

    public record Response(
        String id,
        String name,
        String connectorId,
        Map<String, String> options,
        String secretReference,
        int timeoutSeconds,
        Instant createdAt,
        Instant updatedAt
    ) {
    }

    public record TestResponse(
        String profileId,
        String connectorId,
        boolean reachable,
        String error
    ) {
    }

    public record DiscoveryResponse(
        String profileId,
        String snapshotId,
        Instant discoveredAt,
        DiscoveryDtos.Response discovery
    ) {
    }

    public record SnapshotResponse(
        String id,
        String profileId,
        Instant discoveredAt
    ) {
    }

    public record SourceTargetRequest(
        String sourceProfileId,
        String targetProfileId
    ) {
    }

    public record SourceTargetTestResponse(
        TestResponse source,
        TestResponse target
    ) {
    }
}
