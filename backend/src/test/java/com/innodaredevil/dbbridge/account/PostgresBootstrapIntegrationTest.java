package com.innodaredevil.dbbridge.account;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.NONE,
    properties = {"dbbridge.bootstrap.mode=local", "dbbridge.require-https=false"}
)
@EnabledIfEnvironmentVariable(
    named = "DBBRIDGE_TEST_POSTGRES_URL",
    matches = "jdbc:postgresql://.+"
)
class PostgresBootstrapIntegrationTest {
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @DynamicPropertySource
    static void postgresProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.driver-class-name",
            () -> "org.postgresql.Driver");
        registry.add("spring.datasource.url",
            () -> System.getenv("DBBRIDGE_TEST_POSTGRES_URL"));
        registry.add("spring.datasource.username",
            () -> System.getenv("DBBRIDGE_TEST_POSTGRES_USERNAME"));
        registry.add("spring.datasource.password",
            () -> System.getenv("DBBRIDGE_TEST_POSTGRES_PASSWORD"));
    }

    @Test
    void concurrentPostgresBootstrapsCreateOnlyOneAdmin() throws Exception {
        jdbcTemplate.update("DELETE FROM account_audit_events");
        jdbcTemplate.update("DELETE FROM application_accounts");
        jdbcTemplate.update("DELETE FROM account_bootstrap_state");
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<?> first = executor.submit(() -> bootstrap(ready, start));
            Future<?> second = executor.submit(() -> bootstrap(ready, start));
            boolean allReady = ready.await(10, TimeUnit.SECONDS);
            start.countDown();
            assertTrue(allReady, "PostgreSQL bootstrap workers missed the start barrier");
            first.get(30, TimeUnit.SECONDS);
            second.get(30, TimeUnit.SECONDS);
        } finally {
            start.countDown();
            executor.shutdownNow();
        }

        assertEquals(1, jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM application_accounts WHERE username = 'admin'",
            Integer.class));
        assertEquals(1, jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM account_bootstrap_state WHERE id = 1",
            Integer.class));
    }

    private void bootstrap(CountDownLatch ready, CountDownLatch start) {
        ready.countDown();
        try {
            start.await();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("PostgreSQL bootstrap test interrupted", interrupted);
        }
        new AdministratorBootstrap(jdbcTemplate, "local", "", "default")
            .run(new DefaultApplicationArguments(new String[0]));
    }
}
