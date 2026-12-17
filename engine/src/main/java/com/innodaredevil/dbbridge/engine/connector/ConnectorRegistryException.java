package com.innodaredevil.dbbridge.engine.connector;

public final class ConnectorRegistryException extends IllegalStateException {
    private static final long serialVersionUID = 1L;

    public ConnectorRegistryException(String message) {
        super(message);
    }

    public ConnectorRegistryException(String message, Throwable cause) {
        super(message, cause);
    }
}
