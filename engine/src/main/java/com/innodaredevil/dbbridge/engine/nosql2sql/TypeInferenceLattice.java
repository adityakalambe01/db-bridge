package com.innodaredevil.dbbridge.engine.nosql2sql;

import com.innodaredevil.dbbridge.engine.schema.LogicalType;
import java.util.Set;
import java.util.TreeSet;

/**
 * Conservative type inference lattice for heterogeneous document fields.
 * Never narrows numeric precision and requires explicit user decisions on conflicts.
 */
public final class TypeInferenceLattice {
    private TypeInferenceLattice() {}

    public record InferenceDecision(
        LogicalType inferredType,
        boolean needsUserDecision,
        String warning
    ) {}

    public static InferenceDecision infer(Set<String> rawObservedTypes) {
        Set<String> types = new TreeSet<>(rawObservedTypes);
        types.remove("null");
        if (types.isEmpty()) {
            return new InferenceDecision(
                LogicalType.TEXT, true, "Only null values observed; user must choose target column type");
        }
        if (types.size() == 1) {
            return singleTypeDecision(types.iterator().next());
        }
        if (types.contains("object") || types.contains("array")) {
            return new InferenceDecision(
                LogicalType.JSON,
                true,
                "Mixed nested/scalar types " + types + "; requires JSON column or explicit normalization");
        }
        if (isNumericOnly(types)) {
            return numericWidening(types);
        }
        return new InferenceDecision(
            LogicalType.TEXT,
            true,
            "Incompatible mixed types " + types + "; defaulting requires explicit user approval (JSON/TEXT/union)");
    }

    private static InferenceDecision singleTypeDecision(String type) {
        return switch (type) {
            case "boolean" -> new InferenceDecision(LogicalType.BOOLEAN, false, null);
            case "int32" -> new InferenceDecision(LogicalType.INTEGER, false, null);
            case "int64" -> new InferenceDecision(LogicalType.BIG_INT, false, null);
            case "double" -> new InferenceDecision(LogicalType.DOUBLE, false, null);
            case "decimal" -> new InferenceDecision(LogicalType.DECIMAL, false, null);
            case "string" -> new InferenceDecision(LogicalType.TEXT, false, null);
            case "objectId" -> new InferenceDecision(LogicalType.VARCHAR, false, null);
            case "timestamp" -> new InferenceDecision(LogicalType.TIMESTAMPTZ, false, null);
            case "binary" -> new InferenceDecision(LogicalType.VARBINARY, false, null);
            case "object", "array" -> new InferenceDecision(
                LogicalType.JSON, true, "Structured type '" + type + "' requires normalization policy");
            default -> new InferenceDecision(
                LogicalType.TEXT, true, "Unknown observed type '" + type + "' mapped conservatively to TEXT");
        };
    }

    private static boolean isNumericOnly(Set<String> types) {
        return types.stream().allMatch(t ->
            t.equals("int32") || t.equals("int64") || t.equals("double") || t.equals("decimal"));
    }

    private static InferenceDecision numericWidening(Set<String> types) {
        if (types.contains("decimal")) {
            return new InferenceDecision(
                LogicalType.DECIMAL, false,
                "Widened mixed numeric types " + types + " to DECIMAL");
        }
        if (types.contains("double")) {
            return new InferenceDecision(
                LogicalType.DOUBLE, true,
                "Mixed integer/double types " + types + " widened to DOUBLE; precision loss possible for large int64");
        }
        return new InferenceDecision(
            LogicalType.BIG_INT, false,
            "Widened mixed integer types " + types + " to BIG_INT");
    }
}
