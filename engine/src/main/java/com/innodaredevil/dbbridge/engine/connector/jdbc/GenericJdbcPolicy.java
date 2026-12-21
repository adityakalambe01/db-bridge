package com.innodaredevil.dbbridge.engine.connector.jdbc;

import java.util.List;
import java.util.Set;

/**
 * Security and scope policy for restricted generic JDBC fallback.
 * Generic JDBC never grants DDL generation, dialect inference, or resume
 * guarantees for unknown vendors.
 */
public record GenericJdbcPolicy(
    Set<String> allowedDriverClasses,
    List<String> allowedUrlPrefixes,
    int maxQueryTimeoutSeconds,
    int maxResultRows,
    boolean allowDdl,
    boolean allowResume
) {
    public GenericJdbcPolicy {
        allowedDriverClasses = allowedDriverClasses == null ? Set.of() : Set.copyOf(allowedDriverClasses);
        allowedUrlPrefixes = allowedUrlPrefixes == null ? List.of() : List.copyOf(allowedUrlPrefixes);
        if (maxQueryTimeoutSeconds <= 0 || maxQueryTimeoutSeconds > 600) {
            throw new IllegalArgumentException("maxQueryTimeoutSeconds must be between 1 and 600");
        }
        if (maxResultRows <= 0 || maxResultRows > 100_000) {
            throw new IllegalArgumentException("maxResultRows must be between 1 and 100000");
        }
    }

    public static GenericJdbcPolicy defaultRestricted() {
        return new GenericJdbcPolicy(
            Set.of(
                "org.postgresql.Driver",
                "com.mysql.cj.jdbc.Driver",
                "org.mariadb.jdbc.Driver",
                "com.microsoft.sqlserver.jdbc.SQLServerDriver",
                "org.sqlite.JDBC",
                "org.h2.Driver"),
            List.of(
                "jdbc:postgresql://",
                "jdbc:mysql://",
                "jdbc:mariadb://",
                "jdbc:sqlserver://",
                "jdbc:sqlite:",
                "jdbc:h2:"),
            60,
            10_000,
            false,
            false);
    }
}
