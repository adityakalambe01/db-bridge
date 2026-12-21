package com.innodaredevil.dbbridge.engine.conversion;

import com.innodaredevil.dbbridge.engine.schema.ColumnType;

/**
 * Result of resolving a source column type against a target provider.
 */
public record TypeMappingResult(
    ColumnType targetType,
    ConversionOutcome outcome,
    String warningCode,
    String message,
    boolean overrideApplied
) {
    public TypeMappingResult {
        if (outcome == null) {
            throw new IllegalArgumentException("Conversion outcome is required");
        }
        if (outcome != ConversionOutcome.UNSUPPORTED && targetType == null) {
            throw new IllegalArgumentException("targetType is required unless outcome is UNSUPPORTED");
        }
    }

    public static TypeMappingResult exact(ColumnType targetType) {
        return new TypeMappingResult(targetType, ConversionOutcome.EXACT, null, null, false);
    }

    public static TypeMappingResult compatible(ColumnType targetType, String code, String message) {
        return new TypeMappingResult(targetType, ConversionOutcome.COMPATIBLE, code, message, false);
    }

    public static TypeMappingResult lossy(ColumnType targetType, String code, String message) {
        return new TypeMappingResult(
            targetType, ConversionOutcome.LOSSY_CONFIRMATION_REQUIRED, code, message, false);
    }

    public static TypeMappingResult unsupported(String code, String message) {
        return new TypeMappingResult(null, ConversionOutcome.UNSUPPORTED, code, message, false);
    }

    public boolean requiresConfirmation() {
        return outcome == ConversionOutcome.LOSSY_CONFIRMATION_REQUIRED;
    }
}
