package com.innodaredevil.dbbridge.engine.connector.sqlserver;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class SqlServerStreamingValue extends InputStream {
    private final InputStream input;
    private final List<ByteBudget> budgets = new ArrayList<>();
    private boolean exhausted;
    private boolean closed;
    private boolean failed;
    private long bytesRead;

    SqlServerStreamingValue(InputStream input) {
        this.input = Objects.requireNonNull(input);
    }

    synchronized void addBudget(ByteBudget budget) {
        if (closed || exhausted || failed || bytesRead != 0) {
            throw new IllegalStateException("SQL Server stream is no longer available");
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
        if (length == 0) return 0;
        int boundedLength = length;
        for (ByteBudget budget : budgets) {
            boundedLength = Math.min(boundedLength, budget.remaining());
        }
        if (boundedLength == 0) boundedLength = 1;
        int count = input.read(bytes, offset, boundedLength);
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

    private void consumeSafely(int count) throws IOException {
        try {
            for (ByteBudget budget : budgets) budget.consume(count);
            bytesRead += count;
        } catch (IOException error) {
            failed = true;
            close();
            throw error;
        }
    }

    private void ensureOpen() throws IOException {
        if (closed) throw new IOException("SQL Server stream is closed");
        if (failed) throw new IOException("SQL Server stream exceeded its byte limit");
    }

    static final class ByteBudget {
        private int remaining;

        ByteBudget(int maximumBytes) {
            remaining = maximumBytes;
        }

        synchronized void consume(int count) throws IOException {
            if (count > remaining) {
                throw new IOException("SQL Server stream exceeded its byte limit");
            }
            remaining -= count;
        }

        synchronized int remaining() {
            return remaining;
        }
    }
}
