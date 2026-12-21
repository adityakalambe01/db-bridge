package com.innodaredevil.dbbridge.engine.sql2nosql;

import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.sql.Date;
import java.sql.Time;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.bson.types.Binary;
import org.bson.types.Decimal128;

/**
 * Converts relational scalar values to BSON-compatible values while preserving nulls
 * and exact decimal/temporal/binary semantics. Never leaks raw row values in errors.
 */
public final class BsonValueConverter {
    private BsonValueConverter() {}

    public record ConvertedValue(Object value, String warning) {
        public static ConvertedValue clean(Object value) {
            return new ConvertedValue(value, null);
        }
    }

    public static ConvertedValue convert(String fieldPath, Object raw, int maxBytes) {
        if (raw == null) {
            return ConvertedValue.clean(null);
        }
        if (raw instanceof BigDecimal decimal) {
            return convertDecimal(fieldPath, decimal);
        }
        if (raw instanceof byte[] bytes) {
            checkSize(fieldPath, bytes.length, maxBytes);
            return ConvertedValue.clean(new Binary(bytes));
        }
        if (raw instanceof ByteBuffer buffer) {
            byte[] copy = new byte[buffer.remaining()];
            buffer.duplicate().get(copy);
            checkSize(fieldPath, copy.length, maxBytes);
            return ConvertedValue.clean(new Binary(copy));
        }
        if (raw instanceof UUID uuid) {
            return ConvertedValue.clean(uuid.toString());
        }
        if (raw instanceof Instant instant) {
            return ConvertedValue.clean(java.util.Date.from(instant));
        }
        if (raw instanceof OffsetDateTime odt) {
            return ConvertedValue.clean(java.util.Date.from(odt.toInstant()));
        }
        if (raw instanceof Timestamp ts) {
            return ConvertedValue.clean(java.util.Date.from(ts.toInstant()));
        }
        if (raw instanceof Date sqlDate) {
            return ConvertedValue.clean(sqlDate.toLocalDate().toString());
        }
        if (raw instanceof LocalDate localDate) {
            return ConvertedValue.clean(localDate.toString());
        }
        if (raw instanceof Time sqlTime) {
            return ConvertedValue.clean(sqlTime.toLocalTime().toString());
        }
        if (raw instanceof LocalTime localTime) {
            return ConvertedValue.clean(localTime.toString());
        }
        if (raw instanceof LocalDateTime ldt) {
            return new ConvertedValue(
                java.util.Date.from(ldt.toInstant(ZoneOffset.UTC)),
                "LocalDateTime on '" + fieldPath + "' assumed UTC");
        }
        if (raw instanceof String text) {
            checkSize(fieldPath, text.getBytes(java.nio.charset.StandardCharsets.UTF_8).length, maxBytes);
            return ConvertedValue.clean(text);
        }
        if (raw instanceof Boolean || raw instanceof Integer || raw instanceof Long
            || raw instanceof Double || raw instanceof Float) {
            return ConvertedValue.clean(raw);
        }
        if (raw instanceof Short s) {
            return ConvertedValue.clean(s.intValue());
        }
        if (raw instanceof Byte b) {
            return ConvertedValue.clean(b.intValue());
        }
        return new ConvertedValue(
            raw.toString(),
            "Value type " + raw.getClass().getSimpleName() + " on '" + fieldPath + "' converted to string");
    }

    private static ConvertedValue convertDecimal(String fieldPath, BigDecimal decimal) {
        try {
            return ConvertedValue.clean(new Decimal128(decimal));
        } catch (NumberFormatException error) {
            return new ConvertedValue(
                decimal.toPlainString(),
                "BigDecimal precision on '" + fieldPath + "' exceeded Decimal128; stored as string");
        }
    }

    private static void checkSize(String fieldPath, int sizeBytes, int maxBytes) {
        if (sizeBytes > maxBytes) {
            throw new IllegalArgumentException(
                "Value for field '" + fieldPath + "' exceeds maxDocumentBytes (" + maxBytes + ")");
        }
    }
}
