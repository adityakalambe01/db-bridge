package com.innodaredevil.dbbridge.engine.connector.jdbc;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Evaluates a generic JDBC fallback request against an explicit allowlist
 * policy and produces honest capability explanations for UI, CLI, and API.
 */
public final class GenericJdbcBoundary {
    private GenericJdbcBoundary() {}

    public record GenericJdbcRequest(
        String driverClass,
        String jdbcUrl,
        int queryTimeoutSeconds,
        int maxRows,
        boolean requestsDdl,
        boolean requestsResume,
        String namedCompatibilityProfile
    ) {}

    public record BoundaryDecision(
        boolean allowed,
        boolean ddlAllowed,
        boolean resumeAllowed,
        List<String> reasons,
        List<String> restrictions
    ) {}

    public static BoundaryDecision evaluate(GenericJdbcRequest request, GenericJdbcPolicy policy) {
        if (request == null || policy == null) {
            return new BoundaryDecision(false, false, false,
                List.of("Request and policy are required"), List.of());
        }
        List<String> reasons = new ArrayList<>();
        List<String> restrictions = new ArrayList<>();

        String driver = request.driverClass() == null ? "" : request.driverClass().trim();
        String url = request.jdbcUrl() == null ? "" : request.jdbcUrl().trim();

        if (!policy.allowedDriverClasses().contains(driver)) {
            reasons.add("Driver class '" + driver + "' is not in the generic JDBC allowlist");
        }
        if (url.isEmpty() || containsUnsafeToken(url)) {
            reasons.add("JDBC URL is empty or contains a restricted parameter/scheme");
        } else if (policy.allowedUrlPrefixes().stream().noneMatch(url::startsWith)) {
            reasons.add("JDBC URL prefix is not allowed by the deployment policy");
        }
        if (request.queryTimeoutSeconds() <= 0
            || request.queryTimeoutSeconds() > policy.maxQueryTimeoutSeconds()) {
            reasons.add("Query timeout must be between 1 and " + policy.maxQueryTimeoutSeconds() + "s");
        }
        if (request.maxRows() <= 0 || request.maxRows() > policy.maxResultRows()) {
            reasons.add("maxRows must be between 1 and " + policy.maxResultRows());
        }

        boolean hasNamedProfile = request.namedCompatibilityProfile() != null
            && !request.namedCompatibilityProfile().isBlank();
        boolean ddlAllowed = policy.allowDdl() && hasNamedProfile;
        boolean resumeAllowed = policy.allowResume() && hasNamedProfile;

        if (request.requestsDdl() && !ddlAllowed) {
            reasons.add("DDL generation requires a named compatibility profile and explicit policy opt-in");
        }
        if (request.requestsResume() && !resumeAllowed) {
            reasons.add("Safe resume requires a named compatibility profile and explicit policy opt-in");
        }

        if (!ddlAllowed) {
            restrictions.add("DDL generation disabled for generic JDBC");
        }
        if (!resumeAllowed) {
            restrictions.add("Checkpointing and safe resume disabled for generic JDBC");
        }
        restrictions.add("Dialect behavior is not inferred from JDBC connectivity alone");

        return new BoundaryDecision(
            reasons.isEmpty(), ddlAllowed, resumeAllowed,
            List.copyOf(reasons), List.copyOf(restrictions));
    }

    private static boolean containsUnsafeToken(String url) {
        String lower = url.toLowerCase(Locale.ROOT);
        return lower.contains("allowloadlocalinfile=true")
            || lower.contains("autoDeserialize=true".toLowerCase(Locale.ROOT))
            || lower.contains("init=runscript")
            || lower.contains("socketfactory=")
            || lower.contains("javascript:")
            || lower.contains("ldap:")
            || lower.contains("rmi:")
            || lower.indexOf('\0') >= 0;
    }
}
