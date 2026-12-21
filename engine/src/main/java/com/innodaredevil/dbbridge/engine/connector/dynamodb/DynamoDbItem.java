package com.innodaredevil.dbbridge.engine.connector.dynamodb;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;

public record DynamoDbItem(Map<String, AttributeValue> attributes) {
    public DynamoDbItem {
        if (attributes == null || attributes.isEmpty()) {
            throw DynamoDbErrors.dataError("DYNAMODB_EMPTY_ITEM",
                "DynamoDB item must contain at least one attribute");
        }
        attributes = Map.copyOf(attributes);
    }

    public int serializedSize() {
        long total = 0L;
        for (Map.Entry<String, AttributeValue> entry : attributes.entrySet()) {
            total += entry.getKey().getBytes(StandardCharsets.UTF_8).length;
            total += estimateSize(entry.getValue());
        }
        return total > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) total;
    }

    public Map<String, Object> toPlainMap() {
        Map<String, Object> out = new LinkedHashMap<>();
        attributes.forEach((key, value) -> out.put(key, toPlainValue(value)));
        return out;
    }

    private static Object toPlainValue(AttributeValue value) {
        if (value.s() != null) return value.s();
        if (value.n() != null) return value.n();
        if (value.bool() != null) return value.bool();
        if (Boolean.TRUE.equals(value.nul())) return null;
        if (value.b() != null) return value.b().asByteArray();
        if (value.hasSs()) return List.copyOf(value.ss());
        if (value.hasNs()) return List.copyOf(value.ns());
        if (value.hasBs()) {
            List<byte[]> binaries = new ArrayList<>();
            for (SdkBytes bytes : value.bs()) binaries.add(bytes.asByteArray());
            return binaries;
        }
        if (value.hasL()) {
            List<Object> list = new ArrayList<>();
            for (AttributeValue item : value.l()) list.add(toPlainValue(item));
            return list;
        }
        if (value.hasM()) {
            Map<String, Object> nested = new LinkedHashMap<>();
            value.m().forEach((k, v) -> nested.put(k, toPlainValue(v)));
            return nested;
        }
        return null;
    }

    private static long estimateSize(AttributeValue value) {
        if (value == null) return 0L;
        if (value.s() != null) return value.s().getBytes(StandardCharsets.UTF_8).length;
        if (value.n() != null) return value.n().length() + 4L;
        if (value.bool() != null || Boolean.TRUE.equals(value.nul())) return 1L;
        if (value.b() != null) return value.b().asByteBuffer().remaining();
        if (value.hasSs()) return value.ss().stream().mapToLong(s -> s.getBytes(StandardCharsets.UTF_8).length).sum();
        if (value.hasNs()) return value.ns().stream().mapToLong(n -> n.length() + 4L).sum();
        if (value.hasBs()) return value.bs().stream().mapToLong(b -> b.asByteBuffer().remaining()).sum();
        if (value.hasL()) return 3L + value.l().stream().mapToLong(DynamoDbItem::estimateSize).sum();
        if (value.hasM()) {
            return 3L + value.m().entrySet().stream()
                .mapToLong(e -> e.getKey().getBytes(StandardCharsets.UTF_8).length + estimateSize(e.getValue()))
                .sum();
        }
        return 1L;
    }
}
