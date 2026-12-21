package com.innodaredevil.dbbridge.connection;

import com.innodaredevil.dbbridge.engine.connector.mariadb.MariaDbDiscovery;
import com.innodaredevil.dbbridge.engine.connector.mysql.MySqlDiscovery;
import com.innodaredevil.dbbridge.engine.connector.sqlserver.SqlServerDiscovery;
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

    @Test
    void mapsSqlServerDiscoveryWithWarningsToStableDto() {
        SqlServerDiscovery.SqlServerColumn column = new SqlServerDiscovery.SqlServerColumn(
            "id", "INTEGER", "int", 1, false, true, false,
            null, java.util.Map.of());
        SqlServerDiscovery.SqlServerTable table = new SqlServerDiscovery.SqlServerTable(
            "dbo", "orders", "TABLE", List.of(column),
            List.of(new SqlServerDiscovery.SqlServerKey("orders_pk", "id", 1)),
            List.of(new SqlServerDiscovery.SqlServerIndex("orders_pk", "id", true, true)),
            List.of(), java.util.Map.of());
        SqlServerDiscovery.TypeWarning warning = new SqlServerDiscovery.TypeWarning(
            "dbo", "orders", "shape", "geography",
            "SQLSERVER_UNSUPPORTED_SPATIAL", "Spatial type preserved as metadata");
        SqlServerDiscovery discovery = new SqlServerDiscovery(
            List.of("dbo"), List.of(table), List.of(warning));

        DiscoveryDtos.Response response =
            StableDiscoveryMapper.map("sqlserver", discovery);

        assertEquals("sqlserver", response.provider());
        assertEquals("orders", response.entities().get(0).name());
        assertEquals(1, response.warnings().size());
    }

    @Test
    void mapsMariaDbDiscoveryWithServerMetadataToStableDto() {
        MariaDbDiscovery.MariaDbColumn column = new MariaDbDiscovery.MariaDbColumn(
            "id", "INTEGER", "INT", 1, false, true,
            null, java.util.Map.of());
        MariaDbDiscovery.MariaDbTable table = new MariaDbDiscovery.MariaDbTable(
            "app", "items", "TABLE", List.of(column),
            List.of(new MariaDbDiscovery.MariaDbKey("PRIMARY", "id", 1)),
            List.of(new MariaDbDiscovery.MariaDbIndex("PRIMARY", "id", true, true)),
            List.of());
        MariaDbDiscovery discovery = new MariaDbDiscovery(
            List.of("app"), List.of(table), "11.4.4-MariaDB", "STRICT_TRANS_TABLES");

        DiscoveryDtos.Response response =
            StableDiscoveryMapper.map("mariadb", discovery);

        assertEquals("mariadb", response.provider());
        assertEquals("items", response.entities().get(0).name());
        assertEquals("11.4.4-MariaDB", response.metadata().get("serverVersion"));
    }
}
