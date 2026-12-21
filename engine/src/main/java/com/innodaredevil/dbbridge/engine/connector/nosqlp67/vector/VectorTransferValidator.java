package com.innodaredevil.dbbridge.engine.connector.nosqlp67.vector;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Guards vector migrations against implicit embedding regeneration, dimension
 * mismatches, metric drift, and dropped sparse/dense representations.
 */
public final class VectorTransferValidator {
    private VectorTransferValidator() {}

    public record VectorTransferRequest(
        String sourceProfileId,
        String targetProfileId,
        int sourceDimensions,
        int targetDimensions,
        String sourceMetric,
        String targetMetric,
        boolean sparseVectorsPresent,
        boolean externalEmbeddingRequested
    ) {}

    public record VectorTransferResult(
        boolean allowed,
        List<String> errors,
        List<String> warnings
    ) {}

    public static VectorTransferResult validate(VectorTransferRequest request) {
        if (request == null || request.sourceProfileId() == null || request.sourceProfileId().isBlank()
            || request.targetProfileId() == null || request.targetProfileId().isBlank()) {
            throw new IllegalArgumentException("sourceProfileId and targetProfileId are required");
        }
        VectorProviderSemantics source = VectorBacklogSemantics.findById(request.sourceProfileId())
            .orElseThrow(() -> new IllegalArgumentException(
                "Unknown vector profile: " + request.sourceProfileId()));
        VectorProviderSemantics target = VectorBacklogSemantics.findById(request.targetProfileId())
            .orElseThrow(() -> new IllegalArgumentException(
                "Unknown vector profile: " + request.targetProfileId()));

        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        if (request.externalEmbeddingRequested()) {
            errors.add("External embedding generation or vector regeneration is forbidden during migration");
        }
        if (request.sourceDimensions() <= 0 || request.targetDimensions() <= 0) {
            errors.add("Vector dimensions must be positive");
        } else if (request.sourceDimensions() != request.targetDimensions()) {
            errors.add("Vector dimension mismatch: " + request.sourceDimensions()
                + " -> " + request.targetDimensions());
        }
        String normalizedSource = normalizeMetric(request.sourceMetric());
        String normalizedTarget = normalizeMetric(request.targetMetric());
        if (normalizedSource == null || normalizedTarget == null) {
            errors.add("Non-blank sourceMetric and targetMetric are required");
        } else if (!normalizedSource.equals(normalizedTarget)) {
            errors.add("Distance metric mismatch: " + request.sourceMetric()
                + " -> " + request.targetMetric());
        }
        if (request.sparseVectorsPresent() && !target.supportsDenseAndSparse()) {
            errors.add("Target " + target.displayName()
                + " does not preserve sparse vectors from " + source.displayName());
        }

        return new VectorTransferResult(errors.isEmpty(), List.copyOf(errors), List.copyOf(warnings));
    }

    static String normalizeMetric(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String key = raw.trim().toLowerCase(Locale.ROOT);
        return switch (key) {
            case "cosine" -> "COSINE";
            case "l2", "euclid", "euclidean", "l2-squared", "l2_squared" -> "L2";
            case "ip", "dot", "dotproduct", "dot_product", "inner_product" -> "IP";
            case "hamming" -> "HAMMING";
            case "jaccard" -> "JACCARD";
            case "manhattan", "l1" -> "MANHATTAN";
            default -> key.toUpperCase(Locale.ROOT);
        };
    }
}
