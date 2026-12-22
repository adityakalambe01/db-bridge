package com.innodaredevil.dbbridge.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.innodaredevil.dbbridge.engine.connector.ConnectionConfigNormalizer;
import com.innodaredevil.dbbridge.engine.connector.ConnectionSecretRedactor;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:secinteg;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE",
    "dbbridge.bootstrap.mode=local",
    "dbbridge.require-https=false",
    "dbbridge.rate-limit.enabled=true",
    "dbbridge.rate-limit.max-requests=500",
    "dbbridge.rate-limit.window-seconds=60"
})
class SecurityIntegrationTest {
    @Autowired
    private WebApplicationContext context;

    @Autowired
    private SecurityHeadersFilter securityHeadersFilter;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(context)
            .addFilters(securityHeadersFilter)
            .apply(SecurityMockMvcConfigurers.springSecurity())
            .build();
    }

    @Test
    void publicStatusEndpointReturnsBaselineSecurityHeaders() throws Exception {
        mockMvc.perform(get("/api/v1/status"))
            .andExpect(status().isOk())
            .andExpect(header().string("X-Content-Type-Options", "nosniff"))
            .andExpect(header().string("X-Frame-Options", "DENY"))
            .andExpect(header().string("Referrer-Policy", "no-referrer"))
            .andExpect(header().string("Cross-Origin-Opener-Policy", "same-origin"))
            .andExpect(header().string("Cross-Origin-Resource-Policy", "same-origin"))
            .andExpect(header().string("Cache-Control", "no-store"));
    }

    @Test
    void protectedEndpointsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/connections"))
            .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/catalog"))
            .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/migrations/jobs"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsLinkLocalMetadataAndUnsafeSchemes() {
        ConnectionConfigNormalizer.setDestinationAllowlist("");
        assertThrows(IllegalArgumentException.class,
            () -> ConnectionConfigNormalizer.fromUri(
                "postgresql://169.254.169.254:5432/app", null, Duration.ofSeconds(5)));
        assertThrows(IllegalArgumentException.class,
            () -> ConnectionConfigNormalizer.fromUri(
                "postgresql://127.0.0.1:5432/app", null, Duration.ofSeconds(5)));
        assertThrows(IllegalArgumentException.class,
            () -> ConnectionConfigNormalizer.fromUri(
                "file:///etc/passwd", null, Duration.ofSeconds(5)));
        assertThrows(IllegalArgumentException.class,
            () -> ConnectionConfigNormalizer.fromUri(
                "postgresql://alice:secret@db.example.com:5432/app", null, Duration.ofSeconds(5)));
    }

    @Test
    void redactsCredentialsFromErrorStrings() {
        String raw = "Unable to connect jdbc:postgresql://admin:topsecret@db.internal:5432/prod";
        String redacted = ConnectionSecretRedactor.redact(raw);
        assertFalse(redacted.contains("topsecret"));
        assertTrue(redacted.contains("[REDACTED]") || redacted.contains("***"));
        assertEquals(redacted, ConnectionSecretRedactor.redact(redacted));
    }
}
