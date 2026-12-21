package com.innodaredevil.dbbridge.engine.conversion;

import com.innodaredevil.dbbridge.engine.schema.ColumnType;
import java.util.List;
import java.util.Locale;

/**
 * Resolves source column types to target provider types with explicit outcomes
 * and support for user-configured overrides.
 */
public final class TypeMappingRegistry {
    private final List<TypeOverride> overrides;

    public TypeMappingRegistry() {
        this(List.of());
    }

    public TypeMappingRegistry(List<TypeOverride> overrides) {
        this.overrides = overrides == null ? List.of() : List.copyOf(overrides);
    }

    public TypeMappingResult map(String sourceProvider, ColumnType sourceType, String targetProvider) {
        if (sourceProvider == null || sourceProvider.isBlank()) {
            throw new IllegalArgumentException("sourceProvider is required");
        }
        if (targetProvider == null || targetProvider.isBlank()) {
            throw new IllegalArgumentException("targetProvider is required");
        }
        if (sourceType == null) {
            throw new IllegalArgumentException("sourceType is required");
        }

        String src = sourceProvider.trim().toLowerCase(Locale.ROOT);
        String tgt = targetProvider.trim().toLowerCase(Locale.ROOT);

        for (TypeOverride override : overrides) {
            if (override.matches(src, sourceType.nativeType(), tgt)) {
                return new TypeMappingResult(
                    override.targetType(),
                    ConversionOutcome.COMPATIBLE,
                    "USER_OVERRIDE",
                    override.reason() == null || override.reason().isBlank()
                        ? "Applied configured type override"
                        : override.reason(),
                    true);
            }
        }

        TypeMappingResult temporal = TemporalTypeMapper.map(sourceType, tgt);
        if (temporal != null) {
            return temporal;
        }
        TypeMappingResult primitive = PrimitiveTypeMapper.map(sourceType, tgt);
        if (primitive != null) {
            return primitive;
        }
        return TypeMappingResult.unsupported(
            "UNSUPPORTED_LOGICAL_TYPE",
            "No mapping for " + sourceType.logicalType() + " (" + sourceType.nativeType()
                + ") from " + src + " to " + tgt);
    }

    public List<TypeOverride> overrides() {
        return overrides;
    }

    public static void enforcePolicy(
        String columnRef,
        TypeMappingResult result,
        ConversionPolicy policy
    ) {
        ConversionPolicy effective = policy == null ? ConversionPolicy.STRICT : policy;
        if (result.outcome() == ConversionOutcome.UNSUPPORTED
            && !effective.allowUnsupportedAsWarning()) {
            throw new IllegalStateException(
                "Unsupported conversion for " + columnRef + ": " + result.message());
        }
        if (result.outcome() == ConversionOutcome.LOSSY_CONFIRMATION_REQUIRED
            && !effective.allowLossyConversions()) {
            throw new IllegalStateException(
                "Lossy conversion requires explicit confirmation for " + columnRef
                    + ": " + result.message());
        }
    }
}
