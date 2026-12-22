package com.innodaredevil.dbbridge.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.api.CompatibilityController.CompatibilityRequest;
import com.innodaredevil.dbbridge.engine.connector.ConnectorFamily;
import com.innodaredevil.dbbridge.engine.nosql2nosql.NoSqlPairCompatibilityPlanner.CompatibilityStatus;
import com.innodaredevil.dbbridge.engine.planning.DatabasePairMatrix.DatabasePairEntry;
import com.innodaredevil.dbbridge.engine.planning.DatabasePairMatrix.PairDirection;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CompatibilityControllerTest {
    private final CompatibilityController controller = new CompatibilityController();

    @Test
    void matrixDefaultsToSupportedOnlyAndSupportsDirectionFilter() {
        var supported = controller.matrix(true, null);
        assertTrue(supported.size() >= 15);
        assertTrue(supported.stream().allMatch(DatabasePairEntry::isSupported));

        var all = controller.matrix(false, null);
        assertTrue(all.size() > supported.size());

        var sqlToNoSql = controller.matrix(true, PairDirection.SQL_TO_NOSQL);
        assertEquals(3, sqlToNoSql.size());
        assertFalse(sqlToNoSql.isEmpty());
    }

    @Test
    void checkEnforcesKeyValuePolicyForSqlToRedis() {
        var blocked = controller.check(new CompatibilityRequest(
            ConnectorFamily.SQL, true, ConnectorFamily.KEY_VALUE, true, Set.of(), null));
        assertEquals(CompatibilityStatus.NEEDS_USER_DECISION, blocked.status());
    }
}
