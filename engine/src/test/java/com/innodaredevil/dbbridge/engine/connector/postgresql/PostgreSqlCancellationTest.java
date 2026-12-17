package com.innodaredevil.dbbridge.engine.connector.postgresql;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorConfig;
import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import com.innodaredevil.dbbridge.engine.connector.ConnectorLifecycle;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PostgreSqlCancellationTest {
    @Container
    private static final PostgreSQLContainer<?> POSTGRES =
        new PostgreSQLContainer<>(PostgreSqlTestImage.configuredImage())
            .withDatabaseName("dbbridge")
            .withUsername("dbbridge")
            .withPassword("dbbridge");

    private PostgreSqlConnector connector;

    @BeforeAll
    void setUp() throws SQLException {
        connector = new PostgreSqlConnector(
            secretId -> "dbbridge".equals(secretId) ? "dbbridge" : null);
        try (Connection connection = connection()) {
            connection.createStatement().execute("""
                CREATE FUNCTION dbbridge_test_sleep() RETURNS text
                LANGUAGE plpgsql AS $$
                BEGIN
                  PERFORM pg_sleep(30);
                  RETURN 'done';
                END
                $$
                """);
            connection.createStatement().execute(
                "CREATE VIEW \"interruptible.view\" AS "
                    + "SELECT dbbridge_test_sleep() AS waited");
        }
    }

    @Test
    void interruptedInFlightReadCanBeCancelledAndClosed() throws Exception {
        PostgreSqlReader reader = connector.openReader(
            config(), "public", "interruptible.view");
        CountDownLatch started = new CountDownLatch(1);
        AtomicReference<ConnectorException> failure = new AtomicReference<>();
        Thread readThread = new Thread(() -> {
            started.countDown();
            try {
                reader.readBatch(new ConnectorLifecycle.BatchLimit(1, 1024));
            } catch (ConnectorException error) {
                failure.set(error);
            }
        });
        readThread.start();
        try {
            assertTrue(started.await(5, TimeUnit.SECONDS));
            assertTrue(awaitActiveRead(), "Reader query did not start");
            readThread.interrupt();
            reader.cancel();
            readThread.join(5000);
            assertFalse(readThread.isAlive(), "Cancelled PostgreSQL read did not stop");
            assertNotNull(failure.get(), "Cancelled PostgreSQL read returned successfully");
            assertTrue(reader.isClosed());
        } finally {
            reader.cancel();
            readThread.join(5000);
        }
    }

    private boolean awaitActiveRead() throws SQLException, InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        String sql = """
            SELECT EXISTS (
              SELECT 1 FROM pg_stat_activity
              WHERE pid <> pg_backend_pid()
                AND state = 'active'
                AND query LIKE '%interruptible.view%'
            )
            """;
        while (System.nanoTime() < deadline) {
            try (Connection connection = connection();
                 PreparedStatement statement = connection.prepareStatement(sql);
                 ResultSet result = statement.executeQuery()) {
                result.next();
                if (result.getBoolean(1)) {
                    return true;
                }
            }
            Thread.sleep(25);
        }
        return false;
    }

    private ConnectorConfig config() {
        return new ConnectorConfig(
            "postgresql",
            Map.of(
                "host", POSTGRES.getHost(),
                "port", Integer.toString(POSTGRES.getMappedPort(5432)),
                "database", "dbbridge",
                "username", "dbbridge"),
            new ConnectorConfig.SecretReference("dbbridge"),
            Duration.ofSeconds(10));
    }

    private Connection connection() throws SQLException {
        return DriverManager.getConnection(
            POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }
}
