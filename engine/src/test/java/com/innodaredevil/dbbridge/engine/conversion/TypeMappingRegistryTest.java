package com.innodaredevil.dbbridge.engine.conversion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.schema.ColumnType;
import com.innodaredevil.dbbridge.engine.schema.LogicalType;
import java.util.List;
import org.junit.jupiter.api.Test;

class TypeMappingRegistryTest {
    private final TypeMappingRegistry registry = new TypeMappingRegistry();

    @Test
    void mapsExactCompatibleLossyAndUnsupportedOutcomes() {
        TypeMappingResult exact = registry.map(
            "postgresql", ColumnType.of(LogicalType.INTEGER, "int4"), "mysql");
        assertEquals(ConversionOutcome.EXACT, exact.outcome());
        assertEquals("INT", exact.targetType().nativeType());

        TypeMappingResult uuid = registry.map(
            "postgresql", ColumnType.of(LogicalType.UUID, "uuid"), "mysql");
        assertEquals(ConversionOutcome.COMPATIBLE, uuid.outcome());
        assertEquals("UUID_TO_CHAR36", uuid.warningCode());

        TypeMappingResult tz = registry.map(
            "postgresql", ColumnType.of(LogicalType.TIMESTAMPTZ, "timestamptz"), "mysql");
        assertEquals(ConversionOutcome.LOSSY_CONFIRMATION_REQUIRED, tz.outcome());
        assertTrue(tz.requiresConfirmation());

        TypeMappingResult unknown = registry.map(
            "postgresql", ColumnType.of(LogicalType.OTHER, "tsvector"), "mysql");
        assertEquals(ConversionOutcome.UNSUPPORTED, unknown.outcome());
    }

    @Test
    void narrowsDecimalPrecisionWithExplicitLossyWarningForMySql() {
        ColumnType huge = ColumnType.decimal("numeric(80,10)", 80, 10);
        TypeMappingResult mapped = registry.map("postgresql", huge, "mysql");
        assertEquals(ConversionOutcome.LOSSY_CONFIRMATION_REQUIRED, mapped.outcome());
        assertEquals("DECIMAL_PRECISION_NARROWED", mapped.warningCode());
        assertEquals(65, mapped.targetType().precision());
    }

    @Test
    void strictPolicyBlocksLossyAndUnsupportedConversions() {
        TypeMappingResult tz = registry.map(
            "postgresql", ColumnType.of(LogicalType.TIMESTAMPTZ, "timestamptz"), "sqlite");
        assertThrows(IllegalStateException.class,
            () -> TypeMappingRegistry.enforcePolicy("events.created_at", tz, ConversionPolicy.STRICT));

        TypeMappingResult unknown = registry.map(
            "postgresql", ColumnType.of(LogicalType.OTHER, "citext"), "mysql");
        assertThrows(IllegalStateException.class,
            () -> TypeMappingRegistry.enforcePolicy("users.email", unknown, ConversionPolicy.STRICT));

        ConversionPolicy confirmed = new ConversionPolicy(
            ConversionPolicy.OverflowPolicy.FAIL,
            ConversionPolicy.TruncationPolicy.FAIL,
            ConversionPolicy.RoundingPolicy.HALF_UP,
            true,
            false);
        TypeMappingRegistry.enforcePolicy("events.created_at", tz, confirmed);
    }

    @Test
    void appliesConfiguredUserOverride() {
        TypeOverride override = new TypeOverride(
            "postgresql", "tsvector", "mysql",
            ColumnType.of(LogicalType.TEXT, "LONGTEXT"),
            "Store full-text tokens as plain text");
        TypeMappingRegistry custom = new TypeMappingRegistry(List.of(override));
        TypeMappingResult result = custom.map(
            "postgresql", ColumnType.of(LogicalType.OTHER, "tsvector"), "mysql");
        assertTrue(result.overrideApplied());
        assertEquals(ConversionOutcome.COMPATIBLE, result.outcome());
        assertEquals("LONGTEXT", result.targetType().nativeType());
    }
}
