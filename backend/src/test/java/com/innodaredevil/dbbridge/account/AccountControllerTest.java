package com.innodaredevil.dbbridge.account;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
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
    void acceptsStrongReplacementAndEndsSessions() throws Exception {
        mockMvc.perform(put("/api/v1/account")
                .with(httpBasic("admin", "admin"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"currentPassword":"admin","newPassword":"DBBridge!Secure2026","confirmation":"DBBridge!Secure2026"}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.passwordChangeRequired").value(false));

        mockMvc.perform(delete("/api/v1/account/sessions")
                .with(httpBasic("admin", "DBBridge!Secure2026")))
            .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/account")
                .with(httpBasic("admin", "DBBridge!Secure2026")))
            .andExpect(status().isOk());
    }
}
