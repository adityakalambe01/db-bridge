package com.innodaredevil.dbbridge.engine.sql2nosql;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorFamily;
import com.innodaredevil.dbbridge.engine.schema.ColumnDefinition;
import com.innodaredevil.dbbridge.engine.schema.ColumnType;
import com.innodaredevil.dbbridge.engine.schema.LogicalType;
import com.innodaredevil.dbbridge.engine.schema.NamespaceDefinition;
import com.innodaredevil.dbbridge.engine.schema.RelationalSchema;
import com.innodaredevil.dbbridge.engine.schema.RelationshipDefinition;
import com.innodaredevil.dbbridge.engine.schema.RelationshipDefinition.Cardinality;
import com.innodaredevil.dbbridge.engine.schema.TableDefinition;
import com.innodaredevil.dbbridge.engine.sql2nosql.DocumentMappingSpec.DuplicatePolicy;
import com.innodaredevil.dbbridge.engine.sql2nosql.DocumentMappingSpec.FieldMapping;
import com.innodaredevil.dbbridge.engine.sql2nosql.DocumentMappingSpec.IdStrategy;
import com.innodaredevil.dbbridge.engine.sql2nosql.DocumentMappingSpec.RelationshipPolicy;
import com.innodaredevil.dbbridge.engine.sql2nosql.DocumentMappingSpec.RelationshipStrategy;
import com.innodaredevil.dbbridge.engine.sql2nosql.DocumentMappingSpec.TableMapping;
import com.innodaredevil.dbbridge.engine.sql2nosql.SqlToKeyValueBoundary.KeyValuePolicy;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.bson.types.Binary;
import org.bson.types.Decimal128;
import org.junit.jupiter.api.Test;

class SqlToNoSqlTest {
    @Test
    void rejectsReservedNamesAndCollisions() {
        assertThrows(IllegalArgumentException.class,
            () -> DocumentMappingSpec.validateCollectionName("system.users"));
        assertThrows(IllegalArgumentException.class,
            () -> DocumentMappingSpec.validateDocumentPath("$where"));
        FieldMapping f1 = new FieldMapping("a", "same.path", true, null, null);
        FieldMapping f2 = new FieldMapping("b", "same.path", true, null, null);
        assertThrows(IllegalArgumentException.class, () -> new TableMapping(
            "public", "t", "coll", List.of("id"), IdStrategy.SCALAR_KEY, true, List.of(f1, f2), Map.of()));
    }

    @Test
    void deterministicIdsAreStableForCompositeKeys() {
        Map<String, Object> row = Map.of("tenant_id", "t1", "order_id", 42);
        Object first = DeterministicIdGenerator.generateId(
            "public.orders", List.of("tenant_id", "order_id"), IdStrategy.COMPOSITE_SHA256, row);
        Object second = DeterministicIdGenerator.generateId(
            "public.orders", List.of("tenant_id", "order_id"), IdStrategy.COMPOSITE_SHA256, row);
        assertEquals(first, second);
        assertEquals(64, first.toString().length());
    }

    @Test
    void relationshipPlannerDetectsUnresolvedAndCycles() {
        TableDefinition a = table("a");
        TableDefinition b = table("b");
        RelationshipDefinition r1 = new RelationshipDefinition(
            "a_to_b", "public", "a", List.of("b_id"), "public", "b", List.of("id"), Cardinality.ONE_TO_MANY, false);
        RelationshipDefinition r2 = new RelationshipDefinition(
            "b_to_a", "public", "b", List.of("a_id"), "public", "a", List.of("id"), Cardinality.ONE_TO_MANY, false);
        RelationalSchema schema = new RelationalSchema(
            1, "postgresql", "16", "app",
            List.of(new NamespaceDefinition("public", List.of(a, b), Map.of())),
            List.of(r1, r2), Map.of());

        DocumentMappingSpec missingPolicy = new DocumentMappingSpec(
            1, "app", List.of(), List.of(), DuplicatePolicy.UPSERT, 1024 * 1024, 100);
        var planMissing = RelationshipPlanner.plan(schema, missingPolicy);
        assertFalse(planMissing.readyToExecute());
        assertEquals(List.of("a_to_b", "b_to_a"), planMissing.unresolvedRelationships());

        DocumentMappingSpec cyclic = new DocumentMappingSpec(
            1, "app", List.of(),
            List.of(
                new RelationshipPolicy("a_to_b", RelationshipStrategy.EMBED_MANY, "bs"),
                new RelationshipPolicy("b_to_a", RelationshipStrategy.EMBED_MANY, "as")),
            DuplicatePolicy.UPSERT, 1024 * 1024, 100);
        var planCyclic = RelationshipPlanner.plan(schema, cyclic);
        assertFalse(planCyclic.readyToExecute());
        assertFalse(planCyclic.cycles().isEmpty());
    }

    @Test
    void transformsRowWithNestedPathsDecimalBinaryAndExclusions() {
        TableMapping mapping = new TableMapping(
            "public", "orders", "orders", List.of("id"), IdStrategy.SCALAR_KEY, true,
            List.of(
                new FieldMapping("amount", "payment.amount", true, null, null),
                new FieldMapping("payload", "payload", true, null, null),
                new FieldMapping("created_at", "createdAt", true, null, null),
                new FieldMapping("internal_note", null, false, null, null)),
            Map.of());
        Map<String, Object> row = Map.of(
            "id", 99L,
            "amount", new BigDecimal("19.95"),
            "payload", new byte[]{1, 2, 3},
            "created_at", Instant.parse("2026-01-01T00:00:00Z"),
            "internal_note", "secret");

        var result = DocumentRowTransformer.transform(mapping, row, 1024 * 1024);
        assertEquals(99L, result.document().get("_id"));
        assertTrue(result.document().getEmbedded(List.of("payment", "amount"), Decimal128.class) != null);
        assertTrue(result.document().get("payload") instanceof Binary);
        assertEquals(List.of("internal_note"), result.excludedColumns());
        assertFalse(result.document().containsKey("internal_note"));
    }

    @Test
    void bulkOutcomeFlagsPartialFailuresAndKeyValueBoundaryRejectsMissingPolicy() {
        BulkWriteOutcome partial = new BulkWriteOutcome(
            10, 7, 1, 1, 1, List.of(new BulkWriteOutcome.ItemFailure(8, "id-8", 11000, false, "dup")));
        assertFalse(partial.fullySucceeded());
        assertTrue(partial.partiallySucceeded());

        assertFalse(SqlToKeyValueBoundary.evaluate(ConnectorFamily.KEY_VALUE, null).allowed());
        assertTrue(SqlToKeyValueBoundary.evaluate(
            ConnectorFamily.KEY_VALUE,
            new KeyValuePolicy("orders:", "utf8-hex", "json", 3600L, "overwrite")).allowed());
    }

    private static TableDefinition table(String name) {
        return new TableDefinition(
            "public", name,
            List.of(ColumnDefinition.simple("id", ColumnType.of(LogicalType.BIG_INT, "bigint"), false, 1)),
            null, List.of(), List.of(), List.of(), null, Map.of());
    }
}
