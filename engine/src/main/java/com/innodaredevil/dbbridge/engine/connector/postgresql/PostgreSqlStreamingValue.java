package com.innodaredevil.dbbridge.engine.connector.postgresql;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

public final class PostgreSqlStreamingValue extends InputStream {
    private final InputStream input;
    private final List<ByteBudget> budgets = new ArrayList<>();
    private boolean exhausted;
    private boolean closed;
    private boolean failed;
    private long bytesRead;

    PostgreSqlStreamingValue(InputStream input) {
        this.input = java.util.Objects.requireNonNull(input);
    }

    synchronized void addBudget(ByteBudget budget) {
        if (closed || exhausted || failed || bytesRead != 0) {
            throw new IllegalStateException("PostgreSQL stream is no longer available");
        }
        budgets.add(budget);
    }

    synchronized boolean isFullyConsumed() {
        return exhausted;
    }

    @Override
    public synchronized int read() throws IOException {
        ensureOpen();
        int value = input.read();
        if (value < 0) {
            exhausted = true;
            close();
        } else {
            consumeSafely(1);
        }
        return value;
    }

    @Override
    public synchronized int read(byte[] bytes, int offset, int length) throws IOException {
        ensureOpen();
        int count = input.read(bytes, offset, length);
        if (count < 0) {
            exhausted = true;
            close();
        } else if (count > 0) {
            consumeSafely(count);
        }
        return count;
    }

    @Override
    public synchronized void close() throws IOException {
        if (!closed) {
            closed = true;
            input.close();
        }
    }

    private void consume(int count) throws IOException {
        for (ByteBudget budget : budgets) {
            budget.consume(count);
        }
        bytesRead += count;
    }

    private void consumeSafely(int count) throws IOException {
        try {
            consume(count);
        } catch (IOException error) {
            failed = true;
            throw error;
        }
    }

    private void ensureOpen() throws IOException {
        if (closed) {
            throw new IOException("PostgreSQL stream is closed");
        }
        if (failed) {
            throw new IOException("PostgreSQL stream exceeded its byte limit");
        }
    }

    static final class ByteBudget {
        private int remaining;

        ByteBudget(int maximumBytes) {
            remaining = maximumBytes;
        }

        synchronized void consume(int count) throws IOException {
            if (count > remaining) {
                throw new IOException("PostgreSQL stream exceeded its byte limit");
            }
            remaining -= count;
        }
    }
}
