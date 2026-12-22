package com.innodaredevil.dbbridge.engine.planning;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorCapability;
import com.innodaredevil.dbbridge.engine.connector.ConnectorRegistry;
import com.innodaredevil.dbbridge.engine.planning.DatabasePairMatrix.DatabasePairEntry;
import com.innodaredevil.dbbridge.engine.planning.DatabasePairMatrix.PairDirection;
import com.innodaredevil.dbbridge.engine.planning.DatabasePairMatrix.PairMatrixStatus;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Automated MIG-05 gate verifying that every supported database pair has
 * registered connectors with read/write capabilities and an existing integration test file.
 */
class DatabasePairMatrixTest {
    private static final List<String[]> INITIAL_13_PAIRS = List.of(
        new String[]{"postgresql", "mysql"},
        new String[]{"mysql", "postgresql"},
        new String[]{"postgresql", "sqlite"},
        new String[]{"sqlite", "postgresql"},
        new String[]{"mysql", "sqlite"},
        new String[]{"sqlite", "mysql"},
        new String[]{"postgresql", "mongodb"},
        new String[]{"mysql", "mongodb"},
        new String[]{"sqlite", "mongodb"},
        new String[]{"mongodb", "postgresql"},
        new String[]{"mongodb", "mysql"},
        new String[]{"mongodb", "sqlite"},
        new String[]{"mongodb", "mongodb"}
    );

    @Test
    void initialThirteenPairsAreSupportedWithExistingTestEvidence() {
        ConnectorRegistry registry = ConnectorRegistry.load();
        for (String[] pair : INITIAL_13_PAIRS) {
            DatabasePairEntry entry = DatabasePairMatrix.find(pair[0], pair[1]).orElseThrow(
                () -> new AssertionError("Missing initial pair " + pair[0] + " -> " + pair[1]));
            assertTrue(entry.isSupported(), "Initial pair must be supported: " + pair[0] + " -> " + pair[1]);
            assertFalse(entry.evidenceTestPath().isBlank(), "Missing evidence path for " + entry);
            assertTrue(Files.exists(Path.of(entry.evidenceTestPath())),
                "Missing evidence test file: " + entry.evidenceTestPath());

            var src = registry.findById(entry.sourceId()).orElseThrow();
            var dst = registry.findById(entry.targetId()).orElseThrow();
            assertTrue(src.implementedCapabilities().contains(ConnectorCapability.BOUNDED_READ),
                entry.sourceId() + " must declare BOUNDED_READ");
            assertTrue(dst.implementedCapabilities().contains(ConnectorCapability.BOUNDED_WRITE),
                entry.targetId() + " must declare BOUNDED_WRITE");
        }
    }

    @Test
    void supportedOnlyExcludesPendingPairsAndAllSupportedHaveEvidence() {
        List<DatabasePairEntry> supported = DatabasePairMatrix.supportedOnly();
        assertTrue(supported.size() >= 15);
        assertTrue(supported.stream().allMatch(DatabasePairEntry::isSupported));
        assertTrue(supported.stream().noneMatch(e -> e.status() == PairMatrixStatus.PENDING_INTEGRATION));

        for (DatabasePairEntry entry : supported) {
            assertTrue(Files.exists(Path.of(entry.evidenceTestPath())),
                "Missing evidence file for supported pair: " + entry.evidenceTestPath());
        }

        List<DatabasePairEntry> pending = DatabasePairMatrix.all().stream()
            .filter(e -> !e.isSupported())
            .toList();
        assertFalse(pending.isEmpty());
        assertEquals(6, DatabasePairMatrix.byDirection(PairDirection.SQL_TO_SQL, true).stream()
            .filter(e -> !e.sourceId().equals("h2")).count());
    }
}
