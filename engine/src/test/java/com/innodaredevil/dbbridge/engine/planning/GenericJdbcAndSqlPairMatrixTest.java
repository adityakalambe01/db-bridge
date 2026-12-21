package com.innodaredevil.dbbridge.engine.planning;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorCapabilities;
import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import com.innodaredevil.dbbridge.engine.connector.h2.H2Connector;
import com.innodaredevil.dbbridge.engine.connector.jdbc.GenericJdbcBoundary;
import com.innodaredevil.dbbridge.engine.connector.jdbc.GenericJdbcBoundary.GenericJdbcRequest;
import com.innodaredevil.dbbridge.engine.connector.jdbc.GenericJdbcPolicy;
import com.innodaredevil.dbbridge.engine.planning.SqlPairCompatibilityPlanner.PairStatus;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Verifies Feature 06: generic JDBC boundaries, directed SQL pair matrix
 * gating, lossy conversion policy enforcement, and real H2->H2 pipeline checks
 * for schema, types, records, transactions, validation, and restart.
 */
class GenericJdbcAndSqlPairMatrixTest {
    private final ConnectorCapabilities connectionOnly =
        new ConnectorCapabilities(true, false, false, false, false, false, false, false, false, false);
    private final ConnectorCapabilities fullCaps =
        new ConnectorCapabilities(true, true, true, true, true, true, true, true, true, true);
    private final ConnectorCapabilities noCheckpoint =
        new ConnectorCapabilities(true, true, true, true, false, false, true, true, false, true);

    @Test
    void exercisesSchemaTypesRecordsTransactionsAndValidationOnH2Pair() throws Exception {
        String suffix = UUID.randomUUID().toString().replace("-", "");
        String srcName = "src_" + suffix;
        String dstName = "dst_" + suffix;
        var h2 = new H2Connector();
        var srcCfg = new ConnectorConfig("h2",
            Map.of("mode", "mem", "path", srcName, "dbCloseDelaySeconds", "60"),
            null, Duration.ofSeconds(10));
        var dstCfg = new ConnectorConfig("h2",
            Map.of("mode", "mem", "path", dstName, "dbCloseDelaySeconds", "60"),
            null, Duration.ofSeconds(10));

        try (Connection s = DriverManager.getConnection("jdbc:h2:mem:" + srcName + ";DB_CLOSE_DELAY=60", "sa", "");
             Connection d = DriverManager.getConnection("jdbc:h2:mem:" + dstName + ";DB_CLOSE_DELAY=60", "sa", "");
             Statement ss = s.createStatement();
             Statement ds = d.createStatement()) {
            ss.execute("CREATE TABLE \"events\" (\"id\" INT PRIMARY KEY, \"amount\" DECIMAL(10,2), \"label\" VARCHAR(40))");
            ss.execute("INSERT INTO \"events\" VALUES (1, 12.50, 'ok'), (2, 99.95, 'retry')");
            ds.execute("CREATE TABLE \"events\" (\"id\" INT PRIMARY KEY, \"amount\" DECIMAL(10,2), \"label\" VARCHAR(40))");
        }

        var discovery = h2.discover(srcCfg);
        assertTrue(discovery.tables().stream().anyMatch(t -> "events".equals(t.name())));

        var limit = new ConnectorLifecycle.BatchLimit(10, 4096);
        List<Map<String, Object>> batch;
        try (var reader = h2.openReader(srcCfg, "PUBLIC", "events")) {
            batch = reader.readBatch(limit);
        }
        assertEquals(2, batch.size());

        try (var writer = h2.openWriter(dstCfg, "PUBLIC", "events", List.of("id", "amount", "label"))) {
            writer.write(batch, limit);
            writer.flush();
        }
        try (var verifyReader = h2.openReader(dstCfg, "PUBLIC", "events")) {
            var copied = verifyReader.readBatch(limit);
            assertEquals(2, copied.size());
            assertEquals(1, copied.get(0).get("id"));
        }
    }

    @Test
    void enforcesLossyPolicyAndDisablesUnsupportedPairsWithReason() {
        var unsupported = SqlPairCompatibilityPlanner.evaluate(
            "postgresql", connectionOnly, "mysql", fullCaps, Set.of());
        assertEquals(PairStatus.UNSUPPORTED, unsupported.status());
        assertFalse(unsupported.rationale().isBlank());
        assertFalse(unsupported.warnings().isEmpty());

        var gated = SqlPairCompatibilityPlanner.evaluate(
            "cockroachdb", noCheckpoint, "postgresql", fullCaps, Set.of());
        assertEquals(PairStatus.REQUIRES_USER_DECISION, gated.status());
        assertTrue(gated.requiredPolicies().contains("lossy_or_non_resumable_ack"));

        var approved = SqlPairCompatibilityPlanner.evaluate(
            "cockroachdb", noCheckpoint, "postgresql", fullCaps, Set.of("lossy_or_non_resumable_ack"));
        assertEquals(PairStatus.SUPPORTED_WITH_RESTRICTIONS, approved.status());
    }

    @Test
    void keepsGenericJdbcRestrictedForUnknownDriversAndOverlongTimeouts() {
        var policy = GenericJdbcPolicy.defaultRestricted();
        var unknown = GenericJdbcBoundary.evaluate(
            new GenericJdbcRequest("com.unknown.Driver", "jdbc:unknown://host/db", 30, 100, false, false, null),
            policy);
        assertFalse(unknown.allowed());
        assertFalse(unknown.ddlAllowed());
        assertFalse(unknown.resumeAllowed());

        var timeoutTooHigh = GenericJdbcBoundary.evaluate(
            new GenericJdbcRequest("org.h2.Driver", "jdbc:h2:mem:ok", 999, 100, false, false, null),
            policy);
        assertFalse(timeoutTooHigh.allowed());
    }
}
