package com.innodaredevil.dbbridge.engine.conversion;

import com.innodaredevil.dbbridge.engine.schema.ColumnType;
import java.util.Locale;

/**
 * Explicit user-configured override recorded in the migration configuration snapshot.
 */
public record TypeOverride(
    String sourceProvider,
    String sourceNativeType,
    String targetProvider,
    ColumnType targetType,
    String reason
) {
    public TypeOverride {
        sourceProvider = normalizeKey(sourceProvider, "sourceProvider");
        sourceNativeType = normalizeKey(sourceNativeType, "sourceNativeType");
        targetProvider = normalizeKey(targetProvider, "targetProvider");
        if (targetType == null) {
            throw new IllegalArgumentException("Override targetType is required");
        }
    }

    public boolean matches(String source, String nativeType, String target) {
        return sourceProvider.equals(source.toLowerCase(Locale.ROOT))
            && sourceNativeType.equals(nativeType.toLowerCase(Locale.ROOT))
            && targetProvider.equals(target.toLowerCase(Locale.ROOT));
    }

    private static String normalizeKey(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Override " + field + " is required");
        }
        return value.trim().toLowerCase(Locale.ROOT);
    }
}
