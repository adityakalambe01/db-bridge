package com.innodaredevil.dbbridge.account;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.junit.jupiter.api.BeforeEach;

@SpringBootTest(properties =
    "spring.datasource.url=jdbc:h2:mem:accountcontroller;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE")
@org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
class AccountControllerTest {
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void resetAdministrator() {
        jdbcTemplate.update(
            "UPDATE application_accounts SET username = 'admin', "
                + "password_hash = ?, password_change_required = TRUE "
                + "WHERE username = 'admin'",
            new BCryptPasswordEncoder(12).encode("admin"));
    }

    @Test
    void statusRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/account"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsWrongBasicPassword() throws Exception {
        mockMvc.perform(get("/api/v1/account")
                .with(httpBasic("admin", "wrong-password")))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void statusIsReturnedToAdministrator() throws Exception {
        mockMvc.perform(get("/api/v1/account")
                .with(httpBasic("admin", "admin")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.username").value("admin"));
    }

    @Test
    void blocksProtectedEndpointsUntilPasswordIsRotated() throws Exception {
        mockMvc.perform(get("/actuator/info")
                .with(httpBasic("admin", "admin")))
            .andExpect(status().isForbidden());
    }

    @Test
    void rejectsWeakReplacementPassword() throws Exception {
        mockMvc.perform(put("/api/v1/account")
                .with(httpBasic("admin", "admin"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"currentPassword":"admin","newPassword":"weak","confirmation":"weak"}
                    """))
            .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsIncorrectCurrentPasswordForRotation() throws Exception {
        mockMvc.perform(put("/api/v1/account")
                .with(httpBasic("admin", "admin"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"currentPassword":"incorrect","newPassword":"DBBridge!Secure2026","confirmation":"DBBridge!Secure2026"}
                    """))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void acceptsStrongReplacementAndEndsSessions() throws Exception {
        String unicodePassword = "DBBridge!Secure😀2026";
        mockMvc.perform(put("/api/v1/account")
                .with(httpBasic("admin", "admin"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"currentPassword":"admin","newPassword":"DBBridge!Secure😀2026","confirmation":"DBBridge!Secure😀2026"}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.passwordChangeRequired").value(false));

        String storedHash = jdbcTemplate.queryForObject(
            "SELECT password_hash FROM application_accounts WHERE username = 'admin'",
            String.class);
        assertNotEquals(unicodePassword, storedHash);
        assertTrue(new BCryptPasswordEncoder().matches(unicodePassword, storedHash));

        String encodedCredentials = Base64.getEncoder().encodeToString(
            ("admin:" + unicodePassword).getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(delete("/api/v1/account/sessions")
                .header("Authorization", "Basic " + encodedCredentials))
            .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/account")
                .with(httpBasic("admin", "admin")))
            .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/account")
                .header("Authorization", "Basic " + encodedCredentials))
            .andExpect(status().isOk());
        assertEquals(1, jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM account_audit_events "
                + "WHERE event_type = 'PASSWORD_CHANGED'", Integer.class));
        assertEquals(0, jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM account_audit_events "
                + "WHERE event_type LIKE '%DBBridge!Secure😀2026%'", Integer.class));
    }
}
