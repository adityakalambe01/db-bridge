package com.innodaredevil.dbbridge.engine.nosql2nosql;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Field-level transform policy for {@link NonRelationalEnvelope} records.
 * Supports rename, include/exclude, nested paths, ID remapping, target-only defaults,
 * and explicit source-only field handling without silently dropping data.
 */
public record EnvelopeTransformPolicy(
    List<FieldRule> fieldRules,
    SourceOnlyPolicy sourceOnlyPolicy,
    String idPrefix,
    Map<String, Object> targetDefaults
) {
    public enum SourceOnlyPolicy {
        KEEP_ALL,
        FAIL_UNMAPPED
    }

    public record FieldRule(
        String sourcePath,
        String targetPath,
        boolean included
    ) {
        public FieldRule {
            if (sourcePath == null || sourcePath.isBlank()) {
                throw new IllegalArgumentException("sourcePath is required");
            }
            if (included && (targetPath == null || targetPath.isBlank())) {
                throw new IllegalArgumentException("targetPath is required when included: " + sourcePath);
            }
        }
    }

    public record TransformOutput(
        NonRelationalEnvelope envelope,
        List<String> excludedFields,
        List<String> preservedUnmappedFields
    ) {}

    public EnvelopeTransformPolicy {
        fieldRules = fieldRules == null ? List.of() : List.copyOf(fieldRules);
        sourceOnlyPolicy = sourceOnlyPolicy == null ? SourceOnlyPolicy.KEEP_ALL : sourceOnlyPolicy;
        targetDefaults = targetDefaults == null ? Map.of() : Map.copyOf(targetDefaults);
    }

    public TransformOutput apply(NonRelationalEnvelope source) {
        Map<String, Object> outputPayload = new LinkedHashMap<>();
        List<String> excluded = new ArrayList<>();
        List<String> preservedUnmapped = new ArrayList<>();
        Set<String> handled = new java.util.HashSet<>();

        for (FieldRule rule : fieldRules) {
            handled.add(rule.sourcePath());
            if (!rule.included()) {
                excluded.add(rule.sourcePath());
                continue;
            }
            Object value = readPath(source.payload(), rule.sourcePath());
            if (value != null || hasPath(source.payload(), rule.sourcePath())) {
                writePath(outputPayload, rule.targetPath(), value);
            }
        }

        for (var entry : source.payload().entrySet()) {
            if (handled.contains(entry.getKey())) {
                continue;
            }
            if (sourceOnlyPolicy == SourceOnlyPolicy.FAIL_UNMAPPED) {
                throw new IllegalArgumentException(
                    "Unmapped source-only field '" + entry.getKey() + "' on record " + source.recordId());
            }
            outputPayload.put(entry.getKey(), entry.getValue());
            preservedUnmapped.add(entry.getKey());
        }

        for (var entry : targetDefaults.entrySet()) {
            outputPayload.putIfAbsent(entry.getKey(), entry.getValue());
        }

        String nextId = (idPrefix == null || idPrefix.isBlank())
            ? source.recordId() : idPrefix + source.recordId();

        NonRelationalEnvelope transformed = new NonRelationalEnvelope(
            source.version(), source.sourceProvider(), source.sourceFamily(),
            source.namespace(), source.entity(), nextId,
            outputPayload, source.metadata(), source.ttlSeconds(),
            source.revision(), source.vectorMeta(), source.graphMeta());
        return new TransformOutput(transformed, List.copyOf(excluded), List.copyOf(preservedUnmapped));
    }

    @SuppressWarnings("unchecked")
    private static Object readPath(Map<String, Object> root, String path) {
        String[] parts = path.split("\\.");
        Object current = root;
        for (String part : parts) {
            if (!(current instanceof Map<?, ?> map)) {
                return null;
            }
            current = map.get(part);
        }
        return current;
    }

    private static boolean hasPath(Map<String, Object> root, String path) {
        String[] parts = path.split("\\.");
        Object current = root;
        for (int i = 0; i < parts.length; i++) {
            if (!(current instanceof Map<?, ?> map) || !map.containsKey(parts[i])) {
                return false;
            }
            current = map.get(parts[i]);
        }
        return true;
    }

    @SuppressWarnings("unchecked")
    private static void writePath(Map<String, Object> root, String path, Object value) {
        String[] parts = path.split("\\.");
        Map<String, Object> current = root;
        for (int i = 0; i < parts.length - 1; i++) {
            Object existing = current.get(parts[i]);
            if (existing instanceof Map<?, ?> nested) {
                current = (Map<String, Object>) nested;
            } else {
                Map<String, Object> nested = new LinkedHashMap<>();
                current.put(parts[i], nested);
                current = nested;
            }
        }
        current.put(parts[parts.length - 1], value);
    }
}
