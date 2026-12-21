package com.innodaredevil.dbbridge.engine.conversion;

/**
 * Explicit user policy governing lossy type conversions, overflow, rounding,
 * truncation, null handling, and default expressions.
 */
public record ConversionPolicy(
    OverflowPolicy overflowPolicy,
    TruncationPolicy truncationPolicy,
    RoundingPolicy roundingPolicy,
    boolean allowLossyConversions,
    boolean allowUnsupportedAsWarning
) {
    public static final ConversionPolicy STRICT = new ConversionPolicy(
        OverflowPolicy.FAIL,
        TruncationPolicy.FAIL,
        RoundingPolicy.HALF_UP,
        false,
        false
    );

    public ConversionPolicy {
        overflowPolicy = overflowPolicy == null ? OverflowPolicy.FAIL : overflowPolicy;
        truncationPolicy = truncationPolicy == null ? TruncationPolicy.FAIL : truncationPolicy;
        roundingPolicy = roundingPolicy == null ? RoundingPolicy.HALF_UP : roundingPolicy;
    }

    public enum OverflowPolicy {
        FAIL,
        CLAMP,
        SET_NULL
    }

    public enum TruncationPolicy {
        FAIL,
        TRUNCATE
    }

    public enum RoundingPolicy {
        FAIL,
        HALF_UP,
        HALF_EVEN,
        FLOOR
    }
}
