package com.innodaredevil.dbbridge.engine.planning;

/**
 * Explicit target schema behavior policy. Destructive replace is never the default.
 */
public enum TargetSchemaPolicy {
    FAIL_IF_PRESENT,
    CREATE,
    USE_EXISTING,
    REPLACE_DESTRUCTIVE
}
