package com.innodaredevil.dbbridge.engine.connector.nosqlp345.search;

import java.util.ArrayList;
import java.util.List;

/**
 * Validates search/analytics index migration plans so derived state (mappings,
 * analyzers, aliases) is never confused with raw document copying.
 */
public final class SearchIndexPlanValidator {
    private SearchIndexPlanValidator() {}

    public record SearchPlanRequest(
        String sourceProfileId,
        String targetProfileId,
        boolean mappingAndAnalyzersExported,
        boolean reindexPolicyConfirmed,
        boolean atomicAliasCutoverRequested,
        boolean sourceHasUnstoredFields
    ) {}

    public record SearchPlanResult(
        boolean allowed,
        List<String> errors,
        List<String> warnings
    ) {}

    public static SearchPlanResult validate(SearchPlanRequest request) {
        if (request == null || request.sourceProfileId() == null || request.sourceProfileId().isBlank()
            || request.targetProfileId() == null || request.targetProfileId().isBlank()) {
            throw new IllegalArgumentException("sourceProfileId and targetProfileId are required");
        }
        SearchProviderSemantics source = Phase5SearchSemantics.findById(request.sourceProfileId())
            .orElseThrow(() -> new IllegalArgumentException(
                "Unknown Phase 5 search profile: " + request.sourceProfileId()));
        SearchProviderSemantics target = Phase5SearchSemantics.findById(request.targetProfileId())
            .orElseThrow(() -> new IllegalArgumentException(
                "Unknown Phase 5 search profile: " + request.targetProfileId()));

        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        if (!request.mappingAndAnalyzersExported()) {
            errors.add("Export explicit mappings/analyzers/settings for " + target.displayName()
                + "; copying documents alone does not guarantee search equivalence");
        }
        if (!request.reindexPolicyConfirmed()) {
            errors.add("Explicit reindexPolicyConfirmed is required for derived index state");
        }
        if (request.atomicAliasCutoverRequested() && !target.supportsAliasesOrAtomicSwap()) {
            errors.add(target.displayName() + " does not advertise atomic alias cutover");
        }
        if (request.sourceHasUnstoredFields() && !source.canReconstructUnstoredFields()) {
            warnings.add("Source " + source.displayName()
                + " contains unstored fields that cannot be reconstructed from the index");
        }
        if (source.coordinatedSqlProfile() != null) {
            warnings.add("Coordinate source " + source.displayName()
                + " with SQL profile: " + source.coordinatedSqlProfile());
        }
        if (target.coordinatedSqlProfile() != null) {
            warnings.add("Coordinate target " + target.displayName()
                + " with SQL profile: " + target.coordinatedSqlProfile());
        }

        return new SearchPlanResult(errors.isEmpty(), List.copyOf(errors), List.copyOf(warnings));
    }
}
