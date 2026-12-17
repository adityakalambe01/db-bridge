package com.innodaredevil.dbbridge.engine.connector.postgresql;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorException;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.time.Duration;
import java.util.Properties;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class PostgreSqlReadCursorTest {
    @Test
    void closesResourcesReturnedAfterStartupCancellation() throws Exception {
        CountDownLatch opening = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicInteger connectionCloses = new AtomicInteger();
        AtomicInteger statementCloses = new AtomicInteger();
        AtomicInteger executions = new AtomicInteger();
        PreparedStatement statement = proxy(PreparedStatement.class, (proxy, method, args) -> {
            if ("close".equals(method.getName())) {
                statementCloses.incrementAndGet();
                return null;
            }
            if ("executeQuery".equals(method.getName())) {
                executions.incrementAndGet();
            }
            return null;
        });
        Connection connection = proxy(Connection.class, (proxy, method, args) -> {
            if ("prepareStatement".equals(method.getName())) {
                return statement;
            }
            if ("close".equals(method.getName())) {
                connectionCloses.incrementAndGet();
            }
            return null;
        });
        var settings = new PostgreSqlConfig.ConnectionSettings(
            "jdbc:unused", new Properties(), "user", Duration.ofSeconds(1));
        PostgreSqlReadCursor cursor = new PostgreSqlReadCursor(
            settings, "public", "items", () -> {
                opening.countDown();
                try {
                    if (!release.await(5, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("Test connection opener timed out");
                    }
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                    throw new java.sql.SQLException(error);
                }
                return connection;
            });
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Thread startup = new Thread(() -> {
            try {
                cursor.next();
            } catch (Throwable error) {
                failure.set(error);
            }
        });
        startup.start();
        assertTrue(opening.await(5, TimeUnit.SECONDS));
        cursor.cancel();
        release.countDown();
        startup.join(5000);

        assertTrue(!startup.isAlive());
        assertInstanceOf(ConnectorException.class, failure.get());
        assertEquals(1, connectionCloses.get());
        assertEquals(1, statementCloses.get());
        assertEquals(0, executions.get());
    }

    private static <T> T proxy(Class<T> type, InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(
            type.getClassLoader(), new Class<?>[]{type}, handler));
    }
}
