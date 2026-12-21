package com.innodaredevil.dbbridge.api;

import com.innodaredevil.dbbridge.engine.connector.ConnectorCapabilities;
import com.innodaredevil.dbbridge.engine.connector.jdbc.GenericJdbcBoundary;
import com.innodaredevil.dbbridge.engine.connector.jdbc.GenericJdbcBoundary.BoundaryDecision;
import com.innodaredevil.dbbridge.engine.connector.jdbc.GenericJdbcBoundary.GenericJdbcRequest;
import com.innodaredevil.dbbridge.engine.connector.jdbc.GenericJdbcPolicy;
import com.innodaredevil.dbbridge.engine.connector.sqlprofile.SqlDialectProfile;
import com.innodaredevil.dbbridge.engine.connector.sqlprofile.SqlDialectProfile.TestAccess;
import com.innodaredevil.dbbridge.engine.connector.sqlprofile.SqlDialectProfiles;
import com.innodaredevil.dbbridge.engine.planning.SqlPairCompatibilityPlanner;
import com.innodaredevil.dbbridge.engine.planning.SqlPairCompatibilityPlanner.PairCompatibilityResult;
import java.util.List;
import java.util.Set;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes Phase 07 SQL dialect profiles, directed SQL pair compatibility, and
 * restricted generic JDBC policy checks.
 */
@RestController
@RequestMapping("/api/v1/sql")
public class SqlCoverageController {
    public record SqlCompatibilityRequest(
        String sourceId,
        ConnectorCapabilities sourceCapabilities,
        String targetId,
        ConnectorCapabilities targetCapabilities,
        Set<String> suppliedPolicies
    ) {}

    @GetMapping("/profiles")
    public List<SqlDialectProfile> profiles(
        @RequestParam(required = false) String phase,
        @RequestParam(required = false) TestAccess testAccess
    ) {
        return SqlDialectProfiles.all().stream()
            .filter(p -> phase == null || phase.isBlank() || p.phase().equalsIgnoreCase(phase))
            .filter(p -> testAccess == null || p.testAccess() == testAccess)
            .toList();
    }

    @GetMapping("/profiles/{id}")
    public ResponseEntity<SqlDialectProfile> profileById(@PathVariable String id) {
        return SqlDialectProfiles.findById(id)
            .map(ResponseEntity::ok)
            .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping("/compatibility")
    public PairCompatibilityResult compatibility(@RequestBody SqlCompatibilityRequest request) {
        return SqlPairCompatibilityPlanner.evaluate(
            request.sourceId(),
            request.sourceCapabilities(),
            request.targetId(),
            request.targetCapabilities(),
            request.suppliedPolicies());
    }

    @PostMapping("/generic-jdbc/check")
    public BoundaryDecision checkGenericJdbc(@RequestBody GenericJdbcRequest request) {
        return GenericJdbcBoundary.evaluate(request, GenericJdbcPolicy.defaultRestricted());
    }
}
