package com.innodaredevil.dbbridge.engine.execution;

/**
 * Explicit policy for target key conflicts during migration writes.
 */
public enum ConflictPolicy {
    FAIL,
    IGNORE,
    UPSERT
}
