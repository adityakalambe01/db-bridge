package com.innodaredevil.dbbridge.api;

import com.innodaredevil.dbbridge.engine.connector.ConnectorCapabilities;
import com.innodaredevil.dbbridge.engine.connector.ConnectorFamily;
import com.innodaredevil.dbbridge.engine.nosql2nosql.NoSqlPairCompatibilityPlanner;
import com.innodaredevil.dbbridge.engine.nosql2nosql.NoSqlPairCompatibilityPlanner.CompatibilityResult;
import com.innodaredevil.dbbridge.engine.planning.DatabasePairMatrix;
import com.innodaredevil.dbbridge.engine.planning.DatabasePairMatrix.DatabasePairEntry;
import com.innodaredevil.dbbridge.engine.planning.DatabasePairMatrix.PairDirection;
import com.innodaredevil.dbbridge.engine.sql2nosql.SqlToKeyValueBoundary;
import com.innodaredevil.dbbridge.engine.sql2nosql.SqlToKeyValueBoundary.KeyValuePolicy;
import java.util.List;
import java.util.Set;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes engine pair-compatibility checks so web, CLI, and desktop clients
 * enforce identical pre-write policy validation.
 */
@RestController
@RequestMapping("/api/v1/compatibility")
public class CompatibilityController {
    public record CompatibilityRequest(
        ConnectorFamily sourceFamily,
        boolean sourceBoundedRead,
        ConnectorFamily targetFamily,
        boolean targetBoundedWrite,
        Set<String> suppliedPolicies,
        KeyValuePolicy keyValuePolicy
    ) {}

    @GetMapping("/matrix")
    public List<DatabasePairEntry> matrix(
        @RequestParam(defaultValue = "true") boolean supportedOnly,
        @RequestParam(required = false) PairDirection direction
    ) {
        if (direction != null) {
            return DatabasePairMatrix.byDirection(direction, supportedOnly);
        }
        return supportedOnly ? DatabasePairMatrix.supportedOnly() : DatabasePairMatrix.all();
    }

    @PostMapping("/check")
    public CompatibilityResult check(@RequestBody CompatibilityRequest request) {
        if (request.sourceFamily() == null || request.targetFamily() == null) {
            throw new IllegalArgumentException("sourceFamily and targetFamily are required");
        }
        if (request.sourceFamily() == ConnectorFamily.SQL
            && request.targetFamily() == ConnectorFamily.KEY_VALUE) {
            var kvCheck = SqlToKeyValueBoundary.evaluate(
                request.targetFamily(), request.keyValuePolicy());
            if (!kvCheck.allowed()) {
                return new CompatibilityResult(
                    NoSqlPairCompatibilityPlanner.CompatibilityStatus.NEEDS_USER_DECISION,
                    java.util.List.of("key_namespace", "key_encoding", "value_shape", "collision_policy"),
                    java.util.List.of(kvCheck.reason()),
                    kvCheck.reason());
            }
        }
        ConnectorCapabilities sourceCaps = new ConnectorCapabilities(
            true, true, request.sourceBoundedRead(), false, false, false, false, false, false, false);
        ConnectorCapabilities targetCaps = new ConnectorCapabilities(
            true, true, false, request.targetBoundedWrite(), false, false, false, false, false, false);
        return NoSqlPairCompatibilityPlanner.evaluate(
            request.sourceFamily(), sourceCaps, request.targetFamily(), targetCaps, request.suppliedPolicies());
    }
}
