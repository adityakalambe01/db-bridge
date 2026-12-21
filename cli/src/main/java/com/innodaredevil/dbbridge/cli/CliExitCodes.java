package com.innodaredevil.dbbridge.cli;

/**
 * Documented, stable CLI exit codes for automation and CI integration.
 */
public final class CliExitCodes {
    public static final int OK = 0;
    public static final int INTERNAL_ERROR = 1;
    public static final int USAGE_ERROR = 2;
    public static final int CONNECTION_ERROR = 3;
    public static final int MIGRATION_ERROR = 4;
    public static final int VALIDATION_ERROR = 5;

    private CliExitCodes() {
    }
}
