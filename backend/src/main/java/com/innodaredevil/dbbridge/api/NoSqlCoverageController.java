package com.innodaredevil.dbbridge.api;

import com.innodaredevil.dbbridge.engine.connector.ConnectorCapabilities;
import com.innodaredevil.dbbridge.engine.connector.ConnectorFamily;
import com.innodaredevil.dbbridge.engine.connector.nosqlprofile.NoSqlModelProfile;
import com.innodaredevil.dbbridge.engine.connector.nosqlprofile.NoSqlModelProfile.TestAccess;
import com.innodaredevil.dbbridge.engine.connector.nosqlprofile.NoSqlModelProfiles;
import com.innodaredevil.dbbridge.engine.planning.NoSqlPairCompatibilityPlanner;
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
 * Exposes Phase 08 NoSQL model profiles and directed NoSQL pair compatibility checks.
 */
@RestController
@RequestMapping("/api/v1/nosql")
public class NoSqlCoverageController {
    public record NoSqlCompatibilityRequest(
        String sourceId,
        ConnectorCapabilities sourceCapabilities,
        String targetId,
        ConnectorCapabilities targetCapabilities,
        Set<String> suppliedPolicies
    ) {}

    @GetMapping("/profiles")
    public List<NoSqlModelProfile> profiles(
        @RequestParam(required = false) String phase,
        @RequestParam(required = false) ConnectorFamily family,
        @RequestParam(required = false) TestAccess testAccess
    ) {
        return NoSqlModelProfiles.all().stream()
            .filter(p -> phase == null || phase.isBlank() || p.phase().equalsIgnoreCase(phase))
            .filter(p -> family == null || p.family() == family)
            .filter(p -> testAccess == null || p.testAccess() == testAccess)
            .toList();
    }

    @GetMapping("/profiles/{id}")
    public ResponseEntity<NoSqlModelProfile> profileById(@PathVariable String id) {
        return NoSqlModelProfiles.findById(id)
            .map(ResponseEntity::ok)
            .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping("/compatibility")
    public PairCompatibilityResult compatibility(@RequestBody NoSqlCompatibilityRequest request) {
        return NoSqlPairCompatibilityPlanner.evaluate(
            request.sourceId(),
            request.sourceCapabilities(),
            request.targetId(),
            request.targetCapabilities(),
            request.suppliedPolicies());
    }
}
