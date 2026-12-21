package com.innodaredevil.dbbridge.engine.nosql2sql;

import com.innodaredevil.dbbridge.engine.nosql2sql.DocumentShapeProfile.FieldProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Detects schema/shape evolution during migration relative to a persisted
 * {@link DocumentShapeProfile} and applies an explicit operator policy.
 */
public final class ShapeEvolutionGuard {
    private ShapeEvolutionGuard() {}

    public enum UnknownFieldPolicy {
        FAIL_JOB,
        QUARANTINE_RECORD,
        JSON_OVERFLOW_COLUMN
    }

    public record EvolutionCheck(
        boolean conforming,
        List<String> unseenPaths,
        List<String> typeDrifts,
        UnknownFieldPolicy appliedPolicy
    ) {}

    public static EvolutionCheck check(
        DocumentShapeProfile profile,
        Map<String, Object> document,
        UnknownFieldPolicy policy
    ) {
        List<String> unseen = new ArrayList<>();
        List<String> drifts = new ArrayList<>();
        inspect("", document, profile.fields(), unseen, drifts);
        boolean conforming = unseen.isEmpty() && drifts.isEmpty();
        return new EvolutionCheck(conforming, List.copyOf(unseen), List.copyOf(drifts), policy);
    }

    @SuppressWarnings("unchecked")
    private static void inspect(
        String prefix,
        Map<String, Object> obj,
        Map<String, FieldProfile> known,
        List<String> unseen,
        List<String> drifts
    ) {
        if (obj == null) {
            return;
        }
        for (var entry : obj.entrySet()) {
            String path = prefix.isEmpty() ? entry.getKey() : prefix + "." + entry.getKey();
            FieldProfile fp = known.get(path);
            if (fp == null) {
                unseen.add(path);
                continue;
            }
            Object value = entry.getValue();
            String actualType = DocumentShapeProfiler.classifyType(value);
            if (!fp.observedTypes().contains(actualType)) {
                drifts.add(path + ": expected " + fp.observedTypes() + " but saw " + actualType);
            }
            if (value instanceof Map<?, ?> nested) {
                inspect(path, (Map<String, Object>) nested, known, unseen, drifts);
            }
        }
    }
}
