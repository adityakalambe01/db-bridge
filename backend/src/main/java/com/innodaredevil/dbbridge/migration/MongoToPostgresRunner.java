package com.innodaredevil.dbbridge.migration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.innodaredevil.dbbridge.connection.ConnectionDtos;
import com.innodaredevil.dbbridge.connection.ConnectionProfileRepository;
import com.innodaredevil.dbbridge.connection.ConnectionSecretStore;
import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import com.innodaredevil.dbbridge.engine.connector.mongodb.MongoDbConnector;
import com.innodaredevil.dbbridge.engine.connector.mongodb.MongoDbReader;
import com.innodaredevil.dbbridge.migration.MigrationDtos.DefinitionResponse;
import com.innodaredevil.dbbridge.migration.MigrationDtos.JobResponse;
import com.innodaredevil.dbbridge.migration.MigrationDtos.ProgressUpdateRequest;
import jakarta.annotation.PreDestroy;
import java.security.Principal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.stereotype.Component;

@Component
public class MongoToPostgresRunner {
    private static final int MAX_BATCH_BYTES = 16 * 1024 * 1024;

    private final MigrationLifecycleService lifecycle;
    private final MigrationRepository repository;
    private final ConnectionProfileRepository profiles;
    private final ConnectionSecretStore secretStore;
    private final ObjectMapper mapper = new ObjectMapper();
    private final ExecutorService executor = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "dbbridge-migration-worker");
        t.setDaemon(true);
        return t;
    });

    public MongoToPostgresRunner(MigrationLifecycleService lifecycle,
        MigrationRepository repository, ConnectionProfileRepository profiles,
        ConnectionSecretStore secretStore) {
        this.lifecycle = lifecycle; this.repository = repository;
        this.profiles = profiles; this.secretStore = secretStore;
    }

    @PreDestroy
    public void shutdown() { executor.shutdownNow(); }

    public void launch(Principal principal, UUID jobId) {
        String owner = principal.getName();
        executor.submit(() -> execute(principal, owner, jobId));
    }

    private void execute(Principal principal, String owner, UUID jobId) {
        try {
            JobResponse job = repository.findJob(owner, jobId).orElse(null);
            if (job == null) return;
            DefinitionResponse def = repository.findDefinition(owner, job.definitionId())
                .orElseThrow(() -> new IllegalStateException("Migration definition not found"));
            ConnectionDtos.Response src = profiles.find(owner, job.sourceProfileId());
            ConnectionDtos.Response tgt = profiles.find(owner, job.targetProfileId());
            if (src == null || tgt == null) {
                throw new IllegalStateException("Source or target connection profile not found");
            }
            if (!"mongodb".equals(src.connectorId()) || !"postgresql".equals(tgt.connectorId())) {
                throw new IllegalStateException(
                    "Automated execution currently supports mongodb -> postgresql only "
                        + "(got " + src.connectorId() + " -> " + tgt.connectorId() + ")");
            }
            runMongoToPostgres(principal, owner, job, def, src, tgt);
        } catch (Exception error) {
            safeFail(principal, owner, jobId, error);
        }
    }

    private void runMongoToPostgres(
        Principal principal,
        String owner,
        JobResponse job,
        DefinitionResponse def,
        ConnectionDtos.Response src,
        ConnectionDtos.Response tgt
    ) throws Exception {
        ParsedConfig cfg = parseConfig(def.configJson());
        ConnectorConfig srcCfg = toConnectorConfig(src);
        String targetDb = tgt.options().getOrDefault("database", "").trim();
        String targetHost = tgt.options().getOrDefault("host", "").trim();
        String targetPort = tgt.options().getOrDefault("port", "5432").trim();
        String targetUser = tgt.options().getOrDefault("username", "").trim();
        String targetSchema = safeIdent(tgt.options().getOrDefault("schema", "public"));
        String sslMode = tgt.options().getOrDefault("sslmode", "prefer").trim();
        String jdbcUrl = "jdbc:postgresql://" + targetHost + ":" + targetPort + "/" + targetDb;
        long processed = 0, succeeded = 0, failed = 0;
        MongoDbConnector mongo = new MongoDbConnector();

        String srcPass = resolvePassword(owner, src);
        String tgtPass = resolvePassword(owner, tgt);
        String srcKey = src.secretReference() != null ? "dbbridge.secret." + src.secretReference() : null;
        if (srcKey != null && srcPass != null) System.setProperty(srcKey, srcPass);
        try {
            List<String> collections = cfg.collections().isEmpty()
                ? mongo.discover(srcCfg).collections().stream().map(c -> c.name()).toList()
                : cfg.collections();
            if (collections.isEmpty()) {
                throw new IllegalStateException("No collections found in source MongoDB database");
            }
            Properties props = new Properties();
            props.setProperty("user", targetUser);
            if (tgtPass != null) props.setProperty("password", tgtPass);
            props.setProperty("sslmode", sslMode);

            try (Connection pg = job.dryRun() ? null : DriverManager.getConnection(jdbcUrl, props)) {
                for (String col : collections) {
                    if (isCancelled(owner, job.id())) return;
                    String tableName = safeIdent(cfg.targetMap().getOrDefault(col, col));
                    Map<String, String> columns = new LinkedHashMap<>();
                    try (MongoDbReader reader = mongo.openReader(
                        srcCfg, srcCfg.options().get("database"), col)) {
                        var limit = new ConnectorLifecycle.BatchLimit(cfg.batchSize(), MAX_BATCH_BYTES);
                        while (true) {
                            if (isCancelled(owner, job.id())) return;
                            List<Map<String, Object>> batch = reader.readBatch(limit);
                            if (batch.isEmpty()) break;
                            int batchFail = 0;
                            if (pg != null) {
                                MongoColumnMapper.ensureTableAndColumns(
                                    pg, targetSchema, tableName, columns, batch);
                                batchFail = MongoColumnMapper.writeTypedBatch(
                                    pg, targetSchema, tableName, columns, batch);
                            }
                            processed += batch.size();
                            failed += batchFail;
                            succeeded += (batch.size() - batchFail);
                            lifecycle.recordProgress(
                                principal, job.id(),
                                new ProgressUpdateRequest(
                                    job.totalRecords(), processed, succeeded, 0L, failed, null));
                        }
                    }
                }
            }
            if (isCancelled(owner, job.id())) return;
            lifecycle.transition(principal, job.id(), MigrationJobStatus.VALIDATING, null,
                "Finished copying " + collections.size() + " collection(s)");
            MigrationJobStatus finalStatus = failed > 0
                ? MigrationJobStatus.COMPLETED_WITH_WARNINGS
                : MigrationJobStatus.COMPLETED;
            lifecycle.transition(principal, job.id(), finalStatus, null,
                "Migrated " + succeeded + " succeeded, " + failed + " failed across "
                    + collections.size() + " collection(s)");
        } finally {
            if (srcKey != null) System.clearProperty(srcKey);
        }
    }

    private boolean isCancelled(String owner, UUID jobId) {
        return repository.findJob(owner, jobId)
            .map(j -> j.status() == MigrationJobStatus.CANCELLED)
            .orElse(true);
    }

    private void safeFail(Principal principal, String owner, UUID jobId, Exception error) {
        if (isCancelled(owner, jobId)) return;
        String msg = error.getMessage() == null || error.getMessage().isBlank()
            ? error.getClass().getSimpleName() : error.getMessage();
        try {
            lifecycle.transition(principal, jobId, MigrationJobStatus.FAILED, "MIGRATION_FAILED", msg);
        } catch (RuntimeException ignored) {
        }
    }

    private String resolvePassword(String owner, ConnectionDtos.Response profile) {
        if (profile.secretReference() == null || profile.secretReference().isBlank()) return null;
        return secretStore.withDecryptedSecret(owner, UUID.fromString(profile.id()),
            profile.secretReference(), () -> System.getProperty("dbbridge.secret." + profile.secretReference()));
    }

    private ConnectorConfig toConnectorConfig(ConnectionDtos.Response p) {
        return new ConnectorConfig(p.connectorId(), p.options(),
            p.secretReference() == null ? null : new ConnectorConfig.SecretReference(p.secretReference()),
            Duration.ofSeconds(Math.max(5, p.timeoutSeconds())));
    }

    private ParsedConfig parseConfig(String json) {
        List<String> collections = new ArrayList<>();
        Map<String, String> targetMap = new LinkedHashMap<>();
        int batchSize = 250;
        if (json != null && !json.isBlank()) {
            try {
                JsonNode root = mapper.readTree(json);
                if (root.has("collections") && root.get("collections").isArray()) {
                    root.get("collections").forEach(n -> {
                        if (n.isTextual() && !n.asText().isBlank()) collections.add(n.asText().trim());
                    });
                }
                if (root.has("targetMap") && root.get("targetMap").isObject()) {
                    root.get("targetMap").fields().forEachRemaining(e -> {
                        if (e.getValue().isTextual() && !e.getValue().asText().isBlank()) {
                            targetMap.put(e.getKey(), e.getValue().asText().trim());
                        }
                    });
                }
                if (root.has("batchSize") && root.get("batchSize").isInt()) {
                    batchSize = Math.max(1, Math.min(1000, root.get("batchSize").asInt()));
                }
            } catch (Exception ignored) {
            }
        }
        return new ParsedConfig(collections, targetMap, batchSize);
    }

    private String safeIdent(String raw) {
        String cleaned = raw == null ? "" : raw.trim().replaceAll("[^A-Za-z0-9_]", "_");
        if (cleaned.isEmpty()) throw new IllegalArgumentException("Invalid SQL identifier");
        return cleaned.length() > 63 ? cleaned.substring(0, 63) : cleaned;
    }

    private record ParsedConfig(List<String> collections, Map<String, String> targetMap, int batchSize) {}
}
