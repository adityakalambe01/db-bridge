package com.innodaredevil.dbbridge.engine.connector.sqlopen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorCapabilities;
import com.innodaredevil.dbbridge.engine.connector.ConnectorRegistry;
import com.innodaredevil.dbbridge.engine.planning.SqlPairCompatibilityPlanner;
import com.innodaredevil.dbbridge.engine.planning.SqlPairCompatibilityPlanner.PairStatus;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Evaluates each applicable directed SQL pair involving Phase 2 open and
 * distributed providers (CockroachDB, TiDB, YugabyteDB YSQL, OceanBase, Firebird).
 */
class OpenSqlDirectedPairsTest {
    private final ConnectorRegistry registry = ConnectorRegistry.load();

    private ConnectorCapabilities caps(String id) {
        return registry.all().stream()
            .filter(r -> id.equals(r.metadata().id()))
            .findFirst()
            .orElseThrow(() -> new IllegalStateException("Missing connector: " + id))
            .metadata().capabilities();
    }

    @Test
    void everyOpenSqlPairRequiresExplicitNonResumableAckUntilCheckpointingExists() {
        List<String[]> pairs = List.of(
            new String[]{"postgresql", "cockroachdb"},
            new String[]{"cockroachdb", "postgresql"},
            new String[]{"mysql", "tidb"},
            new String[]{"tidb", "mysql"},
            new String[]{"postgresql", "yugabytedb"},
            new String[]{"yugabytedb", "postgresql"},
            new String[]{"mysql", "oceanbase"},
            new String[]{"oceanbase", "mysql"},
            new String[]{"postgresql", "firebird"},
            new String[]{"firebird", "postgresql"}
        );

        for (String[] pair : pairs) {
            var blocked = SqlPairCompatibilityPlanner.evaluate(
                pair[0], caps(pair[0]), pair[1], caps(pair[1]), Set.of());
            assertEquals(PairStatus.UNSUPPORTED, blocked.status(),
                pair[0] + " -> " + pair[1] + " must remain UNSUPPORTED until bounded read/write exist");
        }
    }

    @Test
    void distributedTargetsSurfaceSerializationRetryWarningsWhenReadWriteDeclared() {
        var readWriteNoDdl = new ConnectorCapabilities(
            true, true, true, true, false, false, true, false, false, true);
        for (String distributed : List.of("cockroachdb", "tidb", "yugabytedb")) {
            var result = SqlPairCompatibilityPlanner.evaluate(
                "postgresql", readWriteNoDdl, distributed, readWriteNoDdl,
                Set.of("lossy_or_non_resumable_ack"));
            assertTrue(result.warnings().stream().anyMatch(w -> w.contains("serialization retry")),
                "Expected serialization retry warning for target " + distributed);
        }
    }
}
