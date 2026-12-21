package com.innodaredevil.dbbridge.engine.conversion;

/**
 * Structured outcome of mapping a source column type to a target provider.
 * Unknown or lossy conversions never succeed silently as EXACT.
 */
public enum ConversionOutcome {
    EXACT,
    COMPATIBLE,
    LOSSY_CONFIRMATION_REQUIRED,
    UNSUPPORTED
}
