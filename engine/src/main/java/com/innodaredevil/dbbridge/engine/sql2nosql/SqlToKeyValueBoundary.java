package com.innodaredevil.dbbridge.engine.sql2nosql;

import com.innodaredevil.dbbridge.engine.connector.ConnectorFamily;

/**
 * Explicit compatibility boundary preventing document-embedding rules from being
 * silently reused for key-value targets such as Redis or DynamoDB.
 */
public final class SqlToKeyValueBoundary {
    private SqlToKeyValueBoundary() {}

    public record KeyValuePolicy(
        String keyNamespace,
        String keyEncoding,
        String valueShape,
        Long ttlSeconds,
        String collisionStrategy
    ) {
        public boolean isComplete() {
            return notBlank(keyNamespace)
                && notBlank(keyEncoding)
                && notBlank(valueShape)
                && notBlank(collisionStrategy);
        }

        private static boolean notBlank(String value) {
            return value != null && !value.isBlank();
        }
    }

    public record BoundaryCheck(boolean allowed, String reason) {}

    public static BoundaryCheck evaluate(ConnectorFamily targetFamily, KeyValuePolicy policy) {
        if (targetFamily != ConnectorFamily.KEY_VALUE) {
            return new BoundaryCheck(true, "Non-key-value target does not require KV policy");
        }
        if (policy == null || !policy.isComplete()) {
            return new BoundaryCheck(
                false,
                "SQL-to-KEY_VALUE requires explicit keyNamespace, keyEncoding, valueShape, "
                    + "and collisionStrategy policies (TTL optional).");
        }
        if (policy.ttlSeconds() != null && policy.ttlSeconds() < 0) {
            return new BoundaryCheck(false, "ttlSeconds must be non-negative when specified");
        }
        return new BoundaryCheck(true, "Explicit SQL-to-KEY_VALUE policy supplied");
    }
}
