package com.innodaredevil.dbbridge.engine.planning;

import java.util.List;

/**
 * Immutable DDL statement and execution plan for a target SQL database.
 */
public record DdlPlan(
    String targetProvider,
    TargetSchemaPolicy policy,
    List<DdlStatement> statements,
    List<String> warnings,
    boolean hasCycles,
    List<String> cyclicTables
) {
    public DdlPlan {
        if (targetProvider == null || targetProvider.isBlank()) {
            throw new IllegalArgumentException("targetProvider is required");
        }
        policy = policy == null ? TargetSchemaPolicy.FAIL_IF_PRESENT : policy;
        statements = statements == null ? List.of() : List.copyOf(statements);
        warnings = warnings == null ? List.of() : List.copyOf(warnings);
        cyclicTables = cyclicTables == null ? List.of() : List.copyOf(cyclicTables);
    }

    public record DdlStatement(
        Kind kind,
        String tableName,
        String sql,
        boolean destructive,
        boolean deferredForCycle
    ) {
        public enum Kind {
            DROP_TABLE,
            CREATE_TABLE,
            CREATE_INDEX,
            ADD_FOREIGN_KEY
        }
    }
}
