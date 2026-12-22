package com.innodaredevil.dbbridge.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SecurityAuditLoggerTest {
    @Test
    void redactsSecretsAndNeutralizesNewlines() {
        SecurityAuditLogger logger = new SecurityAuditLogger();
        String line = logger.formatEvent(
            "admin\ninjected",
            "CONNECTION_TEST",
            "profile:123",
            "FAILURE",
            "Failed connecting to postgres://alice:supersecret@db.internal:5432/app"
        );

        assertFalse(line.contains("supersecret"));
        assertFalse(line.contains("\n"));
        assertTrue(line.contains("action=CONNECTION_TEST"));
        assertTrue(line.contains("outcome=FAILURE"));
    }
}
