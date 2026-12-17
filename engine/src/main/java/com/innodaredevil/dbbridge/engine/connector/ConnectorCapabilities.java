package com.innodaredevil.dbbridge.engine.connector;

public record ConnectorCapabilities(
    boolean connectionTest,
    boolean discovery,
    boolean boundedRead,
    boolean boundedWrite,
    boolean schemaDdl,
    boolean indexes,
    boolean transactions,
    boolean bulkOperations,
    boolean checkpointing,
    boolean validation
) {
    public ConnectorCapabilities {
        if (discovery && !connectionTest) {
            throw new IllegalArgumentException("Discovery requires connection testing");
        }
        if (schemaDdl && !discovery) {
            throw new IllegalArgumentException("Schema DDL requires discovery");
        }
        if (indexes && !schemaDdl) {
            throw new IllegalArgumentException("Index support requires schema DDL");
        }
        if (transactions && !boundedWrite) {
            throw new IllegalArgumentException("Transactions require bounded writes");
        }
        if (bulkOperations && !boundedWrite) {
            throw new IllegalArgumentException("Bulk operations require bounded writes");
        }
        if (checkpointing && !boundedRead) {
            throw new IllegalArgumentException("Checkpointing requires bounded reads");
        }
        if (validation && !boundedRead && !boundedWrite) {
            throw new IllegalArgumentException("Validation requires bounded reads or writes");
        }
    }
}
