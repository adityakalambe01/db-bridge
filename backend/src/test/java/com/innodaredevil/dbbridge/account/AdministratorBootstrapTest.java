package com.innodaredevil.dbbridge.account;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.junit.jupiter.api.BeforeEach;

@SpringBootTest(properties =
    "spring.datasource.url=jdbc:h2:mem:bootstraptcontroller;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE")
class AdministratorBootstrapTest {
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void resetAdministrator() {
        jdbcTemplate.update(
            "UPDATE application_accounts SET password_hash = ?, "
                + "password_change_required = TRUE WHERE username = 'admin'",
            new BCryptPasswordEncoder(12).encode("admin"));
    }

    @Test
    void createsOneLocalAdministratorOnFreshDatabase() {
        Integer count = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM application_accounts WHERE username = 'admin'", Integer.class);
        Boolean changeRequired = jdbcTemplate.queryForObject(
            "SELECT password_change_required FROM application_accounts WHERE username = 'admin'",
            Boolean.class);
        assertEquals(1, count);
        assertTrue(Boolean.TRUE.equals(changeRequired));
    }

    @Test
    void doesNotResetTheAdministratorWhenRestarted() {
        String originalHash = jdbcTemplate.queryForObject(
            "SELECT password_hash FROM application_accounts WHERE username = 'admin'",
            String.class);
        String rotatedHash = new BCryptPasswordEncoder(12).encode("DBBridge!Secure2026");
        jdbcTemplate.update(
            "UPDATE application_accounts SET password_hash = ?, password_change_required = FALSE "
                + "WHERE username = 'admin'",
            rotatedHash);

        AdministratorBootstrap bootstrap = new AdministratorBootstrap(
            jdbcTemplate, "local", "default", "default");
        bootstrap.run(new org.springframework.boot.DefaultApplicationArguments(new String[0]));

        String finalHash = jdbcTemplate.queryForObject(
            "SELECT password_hash FROM application_accounts WHERE username = 'admin'",
            String.class);
        Boolean changeRequired = jdbcTemplate.queryForObject(
            "SELECT password_change_required FROM application_accounts WHERE username = 'admin'",
            Boolean.class);
        assertEquals(rotatedHash, finalHash);
        assertFalse(Boolean.TRUE.equals(changeRequired));
        assertFalse(originalHash.equals(finalHash));
    }

    @Test
    void rejectsProductionDefaultBootstrapPassword() {
        AdministratorBootstrap bootstrap = new AdministratorBootstrap(
            jdbcTemplate, "production", "Short1", "production");
        assertThrows(IllegalStateException.class,
            () -> bootstrap.run(new org.springframework.boot.DefaultApplicationArguments(new String[0])));
    }
}
