package com.innodaredevil.dbbridge.connection;

import com.innodaredevil.dbbridge.engine.connector.mysql.MySqlDiscovery;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class StableDiscoveryMapperTest {
    @Test
    void mapsMysqlDiscoveryToStableDto() {
        MySqlDiscovery.MySqlColumn column = new MySqlDiscovery.MySqlColumn(
            "id", "INTEGER", "INT", 1, false, true,
            null, java.util.Map.of());
        MySqlDiscovery.MySqlTable table = new MySqlDiscovery.MySqlTable(
            "app", "users", "TABLE", List.of(column),
            List.of(new MySqlDiscovery.MySqlKey("PRIMARY", "id", 1)),
            List.of(new MySqlDiscovery.MySqlIndex("PRIMARY", "id", true, true)),
            List.of());
        MySqlDiscovery discovery = new MySqlDiscovery(
            List.of("app"), List.of(table));

        DiscoveryDtos.Response response =
            StableDiscoveryMapper.map("mysql", discovery);

        assertEquals("mysql", response.provider());
        assertEquals("users", response.entities().get(0).name());
        assertEquals("id", response.entities().get(0).fields().get(0).name());
    }
}
