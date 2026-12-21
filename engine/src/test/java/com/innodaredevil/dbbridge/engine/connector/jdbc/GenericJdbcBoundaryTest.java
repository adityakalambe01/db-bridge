package com.innodaredevil.dbbridge.engine.connector.jdbc;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class GenericJdbcBoundaryTest {
    private final GenericJdbcPolicy policy = GenericJdbcPolicy.defaultRestricted();

    @Test
    void allowsApprovedDriverAndUrlWithoutDdlOrResume() {
        var request = new GenericJdbcBoundary.GenericJdbcRequest(
            "org.h2.Driver", "jdbc:h2:mem:sample", 30, 1000, false, false, null);
        var decision = GenericJdbcBoundary.evaluate(request, policy);
        assertTrue(decision.allowed());
        assertFalse(decision.ddlAllowed());
        assertFalse(decision.resumeAllowed());
    }

    @Test
    void rejectsUnknownDriverAndUnsafeTokens() {
        var unknownDriver = new GenericJdbcBoundary.GenericJdbcRequest(
            "com.evil.Driver", "jdbc:evil://host/db", 30, 100, false, false, null);
        assertFalse(GenericJdbcBoundary.evaluate(unknownDriver, policy).allowed());

        var unsafeUrl = new GenericJdbcBoundary.GenericJdbcRequest(
            "org.h2.Driver", "jdbc:h2:mem:x;INIT=RUNSCRIPT FROM 'a.sql'", 30, 100, false, false, null);
        assertFalse(GenericJdbcBoundary.evaluate(unsafeUrl, policy).allowed());
    }

    @Test
    void blocksDdlAndResumeRequestsWithoutProfileAndOptIn() {
        var req = new GenericJdbcBoundary.GenericJdbcRequest(
            "org.postgresql.Driver", "jdbc:postgresql://localhost:5432/app",
            30, 1000, true, true, null);
        var decision = GenericJdbcBoundary.evaluate(req, policy);
        assertFalse(decision.allowed());
        assertFalse(decision.ddlAllowed());
        assertFalse(decision.resumeAllowed());
    }
}
