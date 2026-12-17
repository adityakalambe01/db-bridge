package com.innodaredevil.dbbridge.engine.connector;

public enum ConnectorCapability {
    CONNECTION_TEST,
    DISCOVERY,
    BOUNDED_READ,
    BOUNDED_WRITE,
    SCHEMA_DDL,
    INDEXES,
    TRANSACTIONS,
    BULK_OPERATIONS,
    CHECKPOINTING,
    VALIDATION;

    public boolean isDeclaredBy(ConnectorCapabilities capabilities) {
        return switch (this) {
            case CONNECTION_TEST -> capabilities.connectionTest();
            case DISCOVERY -> capabilities.discovery();
            case BOUNDED_READ -> capabilities.boundedRead();
            case BOUNDED_WRITE -> capabilities.boundedWrite();
            case SCHEMA_DDL -> capabilities.schemaDdl();
            case INDEXES -> capabilities.indexes();
            case TRANSACTIONS -> capabilities.transactions();
            case BULK_OPERATIONS -> capabilities.bulkOperations();
            case CHECKPOINTING -> capabilities.checkpointing();
            case VALIDATION -> capabilities.validation();
        };
    }
}
