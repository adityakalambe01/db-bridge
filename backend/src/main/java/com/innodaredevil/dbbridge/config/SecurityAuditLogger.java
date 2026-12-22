package com.innodaredevil.dbbridge.config;

import com.innodaredevil.dbbridge.engine.connector.ConnectionSecretRedactor;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Emits structured, secret-redacted security audit log lines.
 */
@Component
public class SecurityAuditLogger {
    private static final Logger AUDIT_LOG = LoggerFactory.getLogger("dbbridge.security.audit");

    public String formatEvent(
        String actor,
        String action,
        String resource,
        String outcome,
        String detail
    ) {
        String safeActor = sanitize(actor);
        String safeAction = sanitize(action);
        String safeResource = sanitize(resource);
        String safeOutcome = sanitize(outcome);
        String safeDetail = sanitize(detail);
        return "timestamp=" + Instant.now()
            + " actor=" + safeActor
            + " action=" + safeAction
            + " resource=" + safeResource
            + " outcome=" + safeOutcome
            + " detail=\"" + safeDetail + "\"";
    }

    public void record(
        String actor,
        String action,
        String resource,
        String outcome,
        String detail
    ) {
        AUDIT_LOG.info("{}", formatEvent(actor, action, resource, outcome, detail));
    }

    private static String sanitize(String value) {
        if (value == null || value.isBlank()) {
            return "-";
        }
        String singleLine = value.replace('\n', ' ').replace('\r', ' ');
        return ConnectionSecretRedactor.redact(singleLine).replace('"', '\'');
    }
}
