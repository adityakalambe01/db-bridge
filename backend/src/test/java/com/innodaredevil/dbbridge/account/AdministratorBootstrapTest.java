package com.innodaredevil.dbbridge.account;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.junit.jupiter.api.BeforeEach;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

@SpringBootTest(properties =
    "spring.datasource.url=jdbc:h2:mem:bootstraptcontroller;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE")
class AdministratorBootstrapTest {
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void resetAdministrator() {
        Integer accountCount = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM application_accounts", Integer.class);
        if (accountCount == null || accountCount == 0) {
            jdbcTemplate.update("DELETE FROM account_bootstrap_state");
            new AdministratorBootstrap(jdbcTemplate, "local", "", "default")
                .run(new org.springframework.boot.DefaultApplicationArguments(new String[0]));
        }
        jdbcTemplate.update(
            "UPDATE application_accounts SET password_hash = ?, "
                + "password_change_required = TRUE WHERE username = 'admin'",
            new BCryptPasswordEncoder(12).encode("admin"));
        jdbcTemplate.update(
            "INSERT INTO account_bootstrap_state (id, completed_at) "
                + "SELECT 1, CURRENT_TIMESTAMP WHERE NOT EXISTS "
                + "(SELECT 1 FROM account_bootstrap_state WHERE id = 1)");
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
        String hash = jdbcTemplate.queryForObject(
            "SELECT password_hash FROM application_accounts WHERE username = 'admin'",
            String.class);
        assertNotEquals("admin", hash);
        assertTrue(new BCryptPasswordEncoder(12).matches("admin", hash));
        assertEquals(1, jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM account_bootstrap_state WHERE id = 1", Integer.class));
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
        clearBootstrapData();
        AdministratorBootstrap bootstrap = new AdministratorBootstrap(
            jdbcTemplate, "production", "admin", "production");
        assertThrows(IllegalStateException.class,
            () -> bootstrap.run(new org.springframework.boot.DefaultApplicationArguments(new String[0])));
    }

    @Test
    void rejectsMissingProductionBootstrapPassword() {
        clearBootstrapData();
        AdministratorBootstrap bootstrap = new AdministratorBootstrap(
            jdbcTemplate, "production", "", "production");
        assertThrows(IllegalStateException.class,
            () -> bootstrap.run(new org.springframework.boot.DefaultApplicationArguments(new String[0])));
    }

    @Test
    void doesNotRequireBootstrapSecretAfterCompletion() {
        AdministratorBootstrap bootstrap = new AdministratorBootstrap(
            jdbcTemplate, "production", "", "production");
        bootstrap.run(new org.springframework.boot.DefaultApplicationArguments(new String[0]));
    }

    @Test
    void completesLegacyAccountsWithoutBootstrapSecret() {
        jdbcTemplate.update("DELETE FROM account_bootstrap_state");
        AdministratorBootstrap bootstrap = new AdministratorBootstrap(
            jdbcTemplate, "production", "", "production");
        bootstrap.run(new org.springframework.boot.DefaultApplicationArguments(new String[0]));
        assertEquals(1, jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM account_bootstrap_state WHERE id = 1", Integer.class));
    }

    @Test
    void concurrentFirstRunsCreateOneAdministratorAndBootstrapState() throws Exception {
        jdbcTemplate.update("DELETE FROM account_audit_events");
        jdbcTemplate.update("DELETE FROM application_accounts");
        jdbcTemplate.update("DELETE FROM account_bootstrap_state");

        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<?> first = executor.submit(() -> bootstrapAfterBarrier(ready, start));
            Future<?> second = executor.submit(() -> bootstrapAfterBarrier(ready, start));
            boolean allReady = ready.await(10, TimeUnit.SECONDS);
            start.countDown();
            assertTrue(allReady, "Bootstrap workers did not reach the start barrier");
            first.get(30, TimeUnit.SECONDS);
            second.get(30, TimeUnit.SECONDS);
        } finally {
            start.countDown();
            executor.shutdownNow();
        }

        assertEquals(1, jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM application_accounts WHERE username = 'admin'", Integer.class));
        assertEquals(1, jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM account_bootstrap_state WHERE id = 1", Integer.class));
    }

    private void bootstrapAfterBarrier(CountDownLatch ready, CountDownLatch start) {
        ready.countDown();
        try {
            start.await();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Bootstrap test was interrupted", interrupted);
        }
        new AdministratorBootstrap(jdbcTemplate, "local", "", "default")
            .run(new org.springframework.boot.DefaultApplicationArguments(new String[0]));
    }

    private void clearBootstrapData() {
        jdbcTemplate.update("DELETE FROM account_audit_events");
        jdbcTemplate.update("DELETE FROM application_accounts");
        jdbcTemplate.update("DELETE FROM account_bootstrap_state");
    }
}
