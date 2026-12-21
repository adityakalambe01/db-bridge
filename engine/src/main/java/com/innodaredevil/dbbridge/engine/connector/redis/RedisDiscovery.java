package com.innodaredevil.dbbridge.engine.connector.redis;

import java.util.List;
import java.util.Map;

public record RedisDiscovery(
    int database,
    String keyPattern,
    long sampledKeyCount,
    Map<String, Long> typeCounts,
    Map<String, String> keyspaceInfo,
    List<String> limitations
) {
    public RedisDiscovery {
        typeCounts = Map.copyOf(typeCounts);
        keyspaceInfo = Map.copyOf(keyspaceInfo);
        limitations = List.copyOf(limitations);
    }
}
