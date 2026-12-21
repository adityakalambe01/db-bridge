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
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class MappingAndRelationshipsTest {
    @Test
    void previewReportsExcludedUnmappedColumnsAndUnresolvedRelations() {
        RelationalSchema schema = sampleSchema();
        TableMapping users = new TableMapping(
            "public", "users", "users", List.of("id"), IdStrategy.SCALAR_KEY, true,
            List.of(
                new FieldMapping("id", "userId", true, null, null),
                new FieldMapping("secret", null, false, null, null)),
            Map.of());
        DocumentMappingSpec spec = new DocumentMappingSpec(
            2, "app", List.of(users), List.of(), DuplicatePolicy.UPSERT, 200, 50);

        DocumentMappingPreview preview = DocumentMappingPreview.build(schema, spec);
        assertEquals(2, preview.mappingVersion());
        assertTrue(preview.compatible());
        assertFalse(preview.readyToExecute());
        assertEquals(List.of("secret"), preview.tables().get(0).excludedColumns());
        assertEquals(List.of("email"), preview.tables().get(0).unmappedColumns());
        assertEquals(List.of("user_profile", "user_orders", "order_tags"),
            preview.relationshipPlan().unresolvedRelationships());
        assertTrue(preview.warnings().stream().anyMatch(w -> w.contains("maxDocumentBytes")));
    }

    @Test
    void supportsOneToOneOneToManyAndManyToManyPolicies() {
        RelationalSchema schema = sampleSchema();
        DocumentMappingSpec spec = new DocumentMappingSpec(
            1, "app", List.of(),
            List.of(
                new RelationshipPolicy("user_profile", RelationshipStrategy.EMBED_ONE, "profile"),
                new RelationshipPolicy("user_orders", RelationshipStrategy.EMBED_MANY, "orders"),
                new RelationshipPolicy("order_tags", RelationshipStrategy.JUNCTION_COLLECTION, "order_tags")),
            DuplicatePolicy.UPSERT, 1024 * 1024, 25);

        DocumentMappingPreview preview = DocumentMappingPreview.build(schema, spec);
        assertTrue(preview.compatible());
        assertTrue(preview.readyToExecute());
        assertTrue(preview.warnings().stream().anyMatch(w -> w.contains("maxEmbeddedFanOut=25")));
        assertEquals(4, preview.writeOrder().size());
    }

    @Test
    void rejectsEmbedOneForManyToManyAndReportsMissingColumn() {
        RelationalSchema schema = sampleSchema();
        DocumentMappingSpec invalidM2m = new DocumentMappingSpec(
            1, "app", List.of(),
            List.of(new RelationshipPolicy("order_tags", RelationshipStrategy.EMBED_ONE, "tag")),
            DuplicatePolicy.UPSERT, 1024 * 1024, 10);
        assertThrows(IllegalArgumentException.class, () -> RelationshipPlanner.plan(schema, invalidM2m));

        TableMapping badCol = new TableMapping(
            "public", "users", "users", List.of("id"), IdStrategy.SCALAR_KEY, true,
            List.of(new FieldMapping("missing_col", "missingCol", true, null, null)),
            Map.of());
        DocumentMappingSpec spec = new DocumentMappingSpec(
            1, "app", List.of(badCol), List.of(), DuplicatePolicy.UPSERT, 1024 * 1024, 10);
        DocumentMappingPreview preview = DocumentMappingPreview.build(schema, spec);
        assertFalse(preview.compatible());
        assertTrue(preview.errors().stream().anyMatch(e -> e.contains("missing_col")));
    }

    @Test
    void snapshotPreservesConfigVersionAndDetectsTampering() {
        TableMapping tm = new TableMapping(
            "public", "orders", "orders", List.of("tenant_id", "id"), IdStrategy.COMPOSITE_SHA256, true,
            List.of(new FieldMapping("id", "orderId", true, null, null)), Map.of());
        DocumentMappingSpec spec = new DocumentMappingSpec(
            3, "app", List.of(tm), List.of(), DuplicatePolicy.UPSERT, 1024 * 1024, 100);

        DocumentMappingSnapshot snap = DocumentMappingSnapshot.capture(spec);
        DocumentMappingSpec restored = snap.restore();
        assertEquals(3, restored.version());
        assertEquals(spec, restored);

        DocumentMappingSnapshot tampered = new DocumentMappingSnapshot(
            snap.version(), snap.specJson().replace("orders", "other"), snap.sha256());
        assertThrows(IllegalArgumentException.class, tampered::restore);
    }

    @Test
    void sqlToKeyValueBoundaryBlocksMissingPolicy() {
        assertFalse(SqlToKeyValueBoundary.evaluate(ConnectorFamily.KEY_VALUE, null).allowed());
        assertFalse(SqlToKeyValueBoundary.evaluate(
            ConnectorFamily.KEY_VALUE,
            new KeyValuePolicy("ns:", "", "json", 60L, "skip")).allowed());
        assertTrue(SqlToKeyValueBoundary.evaluate(
            ConnectorFamily.KEY_VALUE,
            new KeyValuePolicy("ns:", "utf8", "json", 60L, "upsert")).allowed());
    }

    private static RelationalSchema sampleSchema() {
        TableDefinition users = new TableDefinition(
            "public", "users",
            List.of(
                ColumnDefinition.simple("id", ColumnType.of(LogicalType.BIG_INT, "bigint"), false, 1),
                ColumnDefinition.simple("email", ColumnType.sized(LogicalType.VARCHAR, "varchar", 255), false, 2),
                ColumnDefinition.simple("secret", ColumnType.of(LogicalType.TEXT, "text"), true, 3)),
            null, List.of(), List.of(), List.of(), null, Map.of());
        TableDefinition profiles = simpleTable("profiles");
        TableDefinition orders = simpleTable("orders");
        TableDefinition tags = simpleTable("tags");

        List<RelationshipDefinition> rels = List.of(
            new RelationshipDefinition("user_profile", "public", "users", List.of("id"),
                "public", "profiles", List.of("user_id"), Cardinality.ONE_TO_ONE, false),
            new RelationshipDefinition("user_orders", "public", "users", List.of("id"),
                "public", "orders", List.of("user_id"), Cardinality.ONE_TO_MANY, false),
            new RelationshipDefinition("order_tags", "public", "orders", List.of("id"),
                "public", "tags", List.of("order_id"), Cardinality.MANY_TO_MANY, false));
        return new RelationalSchema(
            1, "postgresql", "16", "app",
            List.of(new NamespaceDefinition("public", List.of(users, profiles, orders, tags), Map.of())),
            rels, Map.of());
    }

    private static TableDefinition simpleTable(String name) {
        return new TableDefinition(
            "public", name,
            List.of(ColumnDefinition.simple("id", ColumnType.of(LogicalType.BIG_INT, "bigint"), false, 1)),
            null, List.of(), List.of(), List.of(), null, Map.of());
    }
}
