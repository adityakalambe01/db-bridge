package com.innodaredevil.dbbridge.engine.schema;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.schema.ColumnDefinition.GeneratedBehavior;
import com.innodaredevil.dbbridge.engine.schema.TableConstraints.ForeignKey;
import com.innodaredevil.dbbridge.engine.schema.TableConstraints.ForeignKeyAction;
import com.innodaredevil.dbbridge.engine.schema.TableConstraints.Index;
import com.innodaredevil.dbbridge.engine.schema.TableConstraints.PrimaryKey;
import com.innodaredevil.dbbridge.engine.schema.TableConstraints.UniqueConstraint;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CanonicalSchemaTest {
    @Test
    void roundTripsCompositeKeysVendorMetadataAndRelationships() {
        ColumnType numeric = new ColumnType(
            LogicalType.DECIMAL, "numeric(12,2)", null, 12, 2, null, null, List.of(),
            Map.of("pg_oid", "1700"));
        ColumnType array = ColumnType.array("text[]", ColumnType.of(LogicalType.TEXT, "text"));
        TableDefinition orders = new TableDefinition(
            "public",
            "orders",
            List.of(
                new ColumnDefinition("tenant_id", ColumnType.of(LogicalType.BIG_INT, "bigint"),
                    false, null, GeneratedBehavior.NONE, 1, "Tenant", Map.of()),
                new ColumnDefinition("order_id", ColumnType.of(LogicalType.BIG_INT, "bigint"),
                    false, null, GeneratedBehavior.IDENTITY_BY_DEFAULT, 2, null, Map.of()),
                ColumnDefinition.simple("total", numeric, false, 3),
                ColumnDefinition.simple("tags", array, true, 4)),
            new PrimaryKey("pk_orders", List.of("tenant_id", "order_id")),
            List.of(new UniqueConstraint("uq_tenant_order", List.of("tenant_id", "order_id"))),
            List.of(),
            List.of(new Index("idx_orders_total", List.of("total"), false, "btree",
                "total > 0", Map.of("concurrent", "true"))),
            "Orders table",
            Map.of("tablespace", "pg_default"));
        TableDefinition items = new TableDefinition(
            "public",
            "order_items",
            List.of(
                ColumnDefinition.simple("tenant_id", ColumnType.of(LogicalType.BIG_INT, "bigint"), false, 1),
                ColumnDefinition.simple("order_id", ColumnType.of(LogicalType.BIG_INT, "bigint"), false, 2),
                ColumnDefinition.simple("line_no", ColumnType.of(LogicalType.INTEGER, "int4"), false, 3)),
            new PrimaryKey("pk_items", List.of("tenant_id", "order_id", "line_no")),
            List.of(),
            List.of(new ForeignKey("fk_items_order", List.of("tenant_id", "order_id"),
                "public", "orders", List.of("tenant_id", "order_id"),
                ForeignKeyAction.NO_ACTION, ForeignKeyAction.CASCADE, true, Map.of())),
            List.of(),
            null,
            Map.of());
        RelationshipDefinition rel = new RelationshipDefinition(
            "orders_to_items", "public", "order_items", List.of("tenant_id", "order_id"),
            "public", "orders", List.of("tenant_id", "order_id"),
            RelationshipDefinition.Cardinality.MANY_TO_ONE, true);

        RelationalSchema schema = new RelationalSchema(
            RelationalSchema.CURRENT_VERSION, "postgresql", "16.4", "appdb",
            List.of(new NamespaceDefinition("public", List.of(orders, items), Map.of())),
            List.of(rel),
            Map.of("encoding", "UTF8"));

        assertTrue(SchemaValidator.validate(schema).isEmpty());
        String json = SchemaJsonCodec.toJson(schema);
        String jsonAgain = SchemaJsonCodec.toJson(schema);
        assertEquals(json, jsonAgain);

        RelationalSchema restored = SchemaJsonCodec.fromJson(json);
        assertEquals(schema, restored);
    }

    @Test
    void detectsInvalidReferencesAndDuplicateNames() {
        TableDefinition bad = new TableDefinition(
            "public",
            "broken",
            List.of(ColumnDefinition.simple("id", ColumnType.of(LogicalType.INTEGER, "int"), false, 1)),
            new PrimaryKey("pk", List.of("missing_col")),
            List.of(),
            List.of(new ForeignKey("fk_missing", List.of("id"),
                "public", "nonexistent", List.of("id"),
                ForeignKeyAction.NO_ACTION, ForeignKeyAction.NO_ACTION, false, Map.of())),
            List.of(),
            null,
            Map.of());
        RelationalSchema schema = new RelationalSchema(
            1, "postgresql", "16", "db",
            List.of(new NamespaceDefinition("public", List.of(bad), Map.of())),
            List.of(),
            Map.of());

        List<String> errors = SchemaValidator.validate(schema);
        assertEquals(2, errors.size());
        assertThrows(IllegalArgumentException.class, () -> SchemaJsonCodec.toJson(schema));
    }

    @Test
    void comparesSnapshotsForCompatibility() {
        TableDefinition v1Table = new TableDefinition(
            "public", "users",
            List.of(ColumnDefinition.simple("id", ColumnType.of(LogicalType.BIG_INT, "bigint"), false, 1),
                ColumnDefinition.simple("email", ColumnType.of(LogicalType.TEXT, "text"), true, 2)),
            new PrimaryKey("pk_users", List.of("id")), List.of(), List.of(), List.of(), null, Map.of());
        TableDefinition v2Table = new TableDefinition(
            "public", "users",
            List.of(ColumnDefinition.simple("id", ColumnType.of(LogicalType.BIG_INT, "bigint"), false, 1),
                ColumnDefinition.simple("email", ColumnType.of(LogicalType.TEXT, "text"), false, 2),
                ColumnDefinition.simple("name", ColumnType.of(LogicalType.TEXT, "text"), true, 3)),
            new PrimaryKey("pk_users", List.of("id")), List.of(), List.of(), List.of(), null, Map.of());
        RelationalSchema v1 = new RelationalSchema(1, "postgresql", "16", "db",
            List.of(new NamespaceDefinition("public", List.of(v1Table), Map.of())), List.of(), Map.of());
        RelationalSchema v2 = new RelationalSchema(1, "postgresql", "16", "db",
            List.of(new NamespaceDefinition("public", List.of(v2Table), Map.of())), List.of(), Map.of());

        SchemaCompatibility.Report report = SchemaCompatibility.compareSnapshots(v1, v2);
        assertFalse(report.compatible());
        assertEquals(1, report.breakingChanges().size());
        assertEquals(1, report.warnings().size());
    }
}
