package com.innodaredevil.dbbridge.engine.connector.sqlopen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;

class OpenSqlSecurityRegressionTest {
    @Test
    void rejectsJdbcUrlInjectionCharacters() {
        for (String bad : new String[]{
            "host;param=1", "host?ssl=false", "host&x=1",
            "db(bad)", "bad host", "host\nnewline"
        }) {
            assertThrows(ConnectorException.class,
                () -> OpenSqlSupport.requireSafeUrlToken(Map.of("host", bad), "oracle", "host"),
                "Should reject unsafe URL token: " + bad);
        }
        assertEquals("db.internal",
            OpenSqlSupport.requireSafeUrlToken(Map.of("host", "db.internal"), "oracle", "host"));
    }

    @Test
    void refusesToUseRawSecretReferenceIdAsPassword() {
        var noSecret = new ConnectorConfig("h2", Map.of("mode", "mem", "path", "a"), null, Duration.ofSeconds(5));
        assertEquals("", OpenSqlSupport.resolvePassword(noSecret));

        var withSecret = new ConnectorConfig("h2",
            Map.of("mode", "mem", "path", "a"),
            new ConnectorConfig.SecretReference("vault://prod/db-pass"),
            Duration.ofSeconds(5));
        assertThrows(ConnectorException.class, () -> OpenSqlSupport.resolvePassword(withSecret));
    }
}
