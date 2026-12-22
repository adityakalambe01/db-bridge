package com.innodaredevil.dbbridge.connection;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.innodaredevil.dbbridge.engine.connector.ConnectionConfigNormalizer;
import com.innodaredevil.dbbridge.engine.connector.ConnectionSecretRedactor;
import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorDiscoveryService;
import com.innodaredevil.dbbridge.engine.connector.ConnectorRegistry;
import java.security.Principal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.beans.factory.annotation.Value;

@Service
public class ConnectionService {
    private final ConnectionProfileRepository profiles;
    private final ConnectionSecretStore secretStore;
    private final JdbcTemplate jdbc;
    private final ConnectorDiscoveryService discovery;

    public ConnectionService(
        ConnectionProfileRepository profiles,
        ConnectionSecretStore secretStore,
        JdbcTemplate jdbc,
        @Value("${dbbridge.destination.allowlist:}") String destinationAllowlist
    ) {
        this.profiles = profiles;
        this.secretStore = secretStore;
        this.jdbc = jdbc;
        ConnectionConfigNormalizer.setDestinationAllowlist(destinationAllowlist);
        this.discovery = new ConnectorDiscoveryService(ConnectorRegistry.load());
    }

    public List<ConnectionDtos.Response> list(Principal principal) {
        return profiles.list(owner(principal)).stream()
            .map(this::redact).toList();
    }

    public ConnectionDtos.Response create(
        Principal principal,
        ConnectionDtos.WriteRequest request
    ) {
        validateRequest(request);
        ConnectorConfig config = ConnectionRequestNormalizer.normalize(request);
        String secretReference = config.secret() == null ? null : config.secret().secretId();
        boolean hasPassword = request.password() != null && !request.password().isBlank();
        if (hasPassword && (secretReference == null || secretReference.isBlank())) {
            secretReference = "profile-" + UUID.randomUUID();
        }
        ConnectionDtos.Response saved = profiles.create(owner(principal),
            request.name().trim(), config.connectorId(), config.options(),
            secretReference, (int) config.timeout().toSeconds());
        if (hasPassword) {
            secretStore.saveEncryptedPassword(
                owner(principal), UUID.fromString(saved.id()), request.password());
        }
        return redact(saved);
    }

    public ConnectionDtos.Response get(Principal principal, UUID id) {
        ConnectionDtos.Response response = profiles.find(owner(principal), id);
        if (response == null) {
            throw new ResponseStatusException(
                org.springframework.http.HttpStatus.NOT_FOUND,
                "Connection profile not found");
        }
        return redact(response);
    }

    public ConnectionDtos.Response update(
        Principal principal,
        UUID id,
        ConnectionDtos.WriteRequest request
    ) {
        validateRequest(request);
        ConnectorConfig config = ConnectionRequestNormalizer.normalize(request);
        String secretReference = config.secret() == null ? null : config.secret().secretId();
        boolean hasPassword = request.password() != null && !request.password().isBlank();
        if (hasPassword && (secretReference == null || secretReference.isBlank())) {
            secretReference = "profile-" + id;
        }
        ConnectionDtos.Response response = profiles.update(
            owner(principal), id, request.name().trim(), config.connectorId(),
            config.options(), secretReference, (int) config.timeout().toSeconds());
        if (response == null) {
            throw new ResponseStatusException(
                org.springframework.http.HttpStatus.NOT_FOUND,
                "Connection profile not found");
        }
        if (hasPassword) {
            secretStore.saveEncryptedPassword(owner(principal), id, request.password());
        }
        return redact(response);
    }

    public boolean delete(Principal principal, UUID id) {
        return profiles.delete(owner(principal), id);
    }

    public List<ConnectionDtos.SnapshotResponse> snapshots(
        Principal principal,
        UUID profileId
    ) {
        if (profiles.find(owner(principal), profileId) == null) {
            throw new ResponseStatusException(
                org.springframework.http.HttpStatus.NOT_FOUND,
                "Connection profile not found");
        }
        return jdbc.query("""
            SELECT id, profile_id, discovered_at FROM schema_snapshots
            WHERE owner_name = ? AND profile_id = ? ORDER BY discovered_at DESC""",
            (row, index) -> new ConnectionDtos.SnapshotResponse(
                row.getObject("id").toString(), row.getObject("profile_id").toString(),
                row.getTimestamp("discovered_at").toInstant()),
            owner(principal), profileId);
    }

    public ConnectionDtos.TestResponse test(
        Principal principal,
        UUID id
    ) {
        ConnectionDtos.Response profile = get(principal, id);
        return secretStore.withDecryptedSecret(owner(principal), id, profile.secretReference(), () -> {
            discovery.testConnection(config(profile));
            return new ConnectionDtos.TestResponse(
                profile.id(), profile.connectorId(), true, null);
        });
    }

    public ConnectionDtos.SourceTargetTestResponse testSelection(
        Principal principal,
        ConnectionDtos.SourceTargetRequest request
    ) {
        if (request == null || request.sourceProfileId() == null
            || request.targetProfileId() == null) {
            throw new IllegalArgumentException(
                "Both source and target connection profile ids are required");
        }
        return new ConnectionDtos.SourceTargetTestResponse(
            testSide(principal, parseProfileId(request.sourceProfileId())),
            testSide(principal, parseProfileId(request.targetProfileId())));
    }

    private ConnectionDtos.TestResponse testSide(
        Principal principal,
        UUID id
    ) {
        try {
            return test(principal, id);
        } catch (RuntimeException error) {
            ConnectionDtos.Response profile = profiles.find(owner(principal), id);
            String profileId = profile == null ? id.toString() : profile.id();
            String connectorId = profile == null ? "unknown" : profile.connectorId();
            String detail = error.getMessage();
            if (detail == null || detail.isBlank()) {
                detail = "The connection test failed";
            }
            return new ConnectionDtos.TestResponse(
                profileId, connectorId, false, ConnectionSecretRedactor.redact(detail));
        }
    }

    public ConnectionDtos.DiscoveryResponse discover(
        Principal principal,
        UUID id,
        int limit
    ) {
        ConnectionDtos.Response profile = get(principal, id);
        Object discovered = secretStore.withDecryptedSecret(
            owner(principal), id, profile.secretReference(), () -> discovery.discover(config(profile)));
        DiscoveryDtos.Response stable = StableDiscoveryMapper.map(
            profile.connectorId(), discovered);
        UUID snapshotId = UUID.randomUUID();
        Instant now = Instant.now();
        jdbc.update("""
            INSERT INTO schema_snapshots (id, profile_id, owner_name, discovery_json, discovered_at)
            VALUES (?, ?, ?, ?, ?)""",
            snapshotId, UUID.fromString(profile.id()), owner(principal), json(stable), Timestamp.from(now));
        return new ConnectionDtos.DiscoveryResponse(profile.id(), snapshotId.toString(), now, bounded(stable, limit));
    }

    private ConnectorConfig config(ConnectionDtos.Response profile) {
        return new ConnectorConfig(
            profile.connectorId(), profile.options(),
            profile.secretReference() == null ? null
                : new ConnectorConfig.SecretReference(profile.secretReference()),
            Duration.ofSeconds(profile.timeoutSeconds()));
    }

    private void validateRequest(ConnectionDtos.WriteRequest request) {
        if (request == null || request.name() == null || request.name().isBlank()) {
            throw new IllegalArgumentException("Connection profile name is required");
        }
    }

    private ConnectionDtos.Response redact(ConnectionDtos.Response response) {
        return new ConnectionDtos.Response(
            response.id(), response.name(), response.connectorId(),
            ConnectionSecretRedactor.redactOptions(response.options()),
            response.secretReference(), response.timeoutSeconds(),
            response.createdAt(), response.updatedAt());
    }

    private DiscoveryDtos.Response bounded(DiscoveryDtos.Response discovered, int limit) {
        int safeLimit = Math.max(1, Math.min(limit <= 0 ? 100 : limit, 1000));
        return new DiscoveryDtos.Response(
            discovered.provider(),
            discovered.namespaces().stream().limit(safeLimit).toList(),
            discovered.entities().stream().limit(safeLimit).toList(),
            discovered.relationships().stream().limit(safeLimit).toList(),
            discovered.warnings(),
            discovered.metadata());
    }

    private String json(Object value) {
        if (value == null) return "{}";
        try {
            String json = new ObjectMapper().writeValueAsString(value);
            return ConnectionSecretRedactor.redact(json);
        } catch (JsonProcessingException error) {
            throw new IllegalArgumentException(
                "Discovery snapshot could not be serialized");
        }
    }

    private String owner(Principal principal) {
        if (principal == null || principal.getName() == null || principal.getName().isBlank()) {
            throw new IllegalArgumentException("Authenticated owner is required");
        }
        return principal.getName();
    }

    private UUID parseProfileId(String value) {
        try {
            return UUID.fromString(value);
        } catch (RuntimeException error) {
            throw new IllegalArgumentException("Invalid connection profile id");
        }
    }
}
