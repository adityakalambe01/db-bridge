package com.innodaredevil.dbbridge.api;

import com.innodaredevil.dbbridge.engine.nosql2sql.DocumentShapeProfile;
import com.innodaredevil.dbbridge.engine.nosql2sql.DocumentShapeProfiler;
import com.innodaredevil.dbbridge.engine.nosql2sql.NormalizationPlanner;
import com.innodaredevil.dbbridge.engine.nosql2sql.NormalizationPlanner.NormalizationPlan;
import com.innodaredevil.dbbridge.engine.nosql2sql.NormalizationPlanner.Strategy;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes NoSQL-to-SQL document shape profiling and normalization planning APIs.
 */
@RestController
@RequestMapping("/api/v1/nosql-to-sql")
public class NoSqlToSqlController {
    public record ProfileRequest(
        String sourceProvider,
        String namespace,
        String collection,
        List<Map<String, Object>> sampleDocuments,
        int maxDocuments
    ) {}

    public record PlanRequest(
        DocumentShapeProfile profile,
        String targetSchema,
        String targetTable,
        Strategy nestedStrategy,
        boolean includeOverflowJsonColumn
    ) {}

    @PostMapping("/profile")
    public DocumentShapeProfile profile(@RequestBody ProfileRequest request) {
        if (request == null || request.sampleDocuments() == null) {
            throw new IllegalArgumentException("sampleDocuments are required");
        }
        int limit = request.maxDocuments() > 0 ? request.maxDocuments() : 1000;
        return DocumentShapeProfiler.profile(
            request.sourceProvider(), request.namespace(), request.collection(),
            request.sampleDocuments(), limit);
    }

    @PostMapping("/normalize-plan")
    public NormalizationPlan normalizePlan(@RequestBody PlanRequest request) {
        if (request == null || request.profile() == null) {
            throw new IllegalArgumentException("profile is required");
        }
        return NormalizationPlanner.plan(
            request.profile(),
            request.targetSchema(),
            request.targetTable(),
            request.nestedStrategy() == null ? Strategy.JSON_COLUMN : request.nestedStrategy(),
            request.includeOverflowJsonColumn());
    }
}
