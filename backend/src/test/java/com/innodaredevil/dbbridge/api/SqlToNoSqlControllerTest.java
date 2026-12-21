package com.innodaredevil.dbbridge.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.schema.ColumnDefinition;
import com.innodaredevil.dbbridge.engine.schema.ColumnType;
import com.innodaredevil.dbbridge.engine.schema.LogicalType;
import com.innodaredevil.dbbridge.engine.schema.NamespaceDefinition;
import com.innodaredevil.dbbridge.engine.schema.RelationalSchema;
import com.innodaredevil.dbbridge.engine.schema.TableDefinition;
import com.innodaredevil.dbbridge.engine.sql2nosql.DocumentMappingSpec;
import com.innodaredevil.dbbridge.engine.sql2nosql.DocumentMappingSpec.DuplicatePolicy;
import com.innodaredevil.dbbridge.engine.sql2nosql.DocumentMappingSpec.FieldMapping;
import com.innodaredevil.dbbridge.engine.sql2nosql.DocumentMappingSpec.IdStrategy;
import com.innodaredevil.dbbridge.engine.sql2nosql.DocumentMappingSpec.TableMapping;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SqlToNoSqlControllerTest {
    private final SqlToNoSqlController controller = new SqlToNoSqlController();

    @Test
    void previewReturnsExcludedColumnsAndWarnings() {
        TableDefinition table = new TableDefinition(
            "public", "users",
            List.of(
                ColumnDefinition.simple("id", ColumnType.of(LogicalType.BIG_INT, "bigint"), false, 1),
                ColumnDefinition.simple("secret", ColumnType.of(LogicalType.TEXT, "text"), true, 2)),
            null, List.of(), List.of(), List.of(), null, Map.of());
        RelationalSchema schema = new RelationalSchema(
            1, "postgresql", "16", "app",
            List.of(new NamespaceDefinition("public", List.of(table), Map.of())),
            List.of(), Map.of());
        TableMapping tm = new TableMapping(
            "public", "users", "users", List.of("id"), IdStrategy.SCALAR_KEY, true,
            List.of(
                new FieldMapping("id", "userId", true, null, null),
                new FieldMapping("secret", null, false, null, null)),
            Map.of());
        DocumentMappingSpec spec = new DocumentMappingSpec(
            1, "app", List.of(tm), List.of(), DuplicatePolicy.UPSERT, 1024 * 1024, 100);

        var preview = controller.preview(new SqlToNoSqlController.PreviewRequest(schema, spec));
        assertTrue(preview.compatible());
        assertEquals(List.of("secret"), preview.tables().get(0).excludedColumns());
        assertTrue(preview.warnings().stream().anyMatch(w -> w.contains("secret")));
    }

    @Test
    void rejectsNullRequestFields() {
        assertThrows(IllegalArgumentException.class,
            () -> controller.preview(new SqlToNoSqlController.PreviewRequest(null, null)));
    }

    @Test
    void exportsValidationReportAsJsonAndCsv() {
        var report = new com.innodaredevil.dbbridge.engine.sql2nosql.DocumentValidationReport(
            com.innodaredevil.dbbridge.engine.sql2nosql.DocumentValidationReport.ValidationLevel.KEYS_AND_COUNTS,
            "postgresql", "mongodb", false, true, 10, 10, 0, 0, 0,
            List.of("secret"), List.of(), List.of("=warn"));
        var jsonResp = controller.exportReport(report, "json");
        assertEquals(200, jsonResp.getStatusCode().value());
        var csvResp = controller.exportReport(report, "csv");
        assertEquals(200, csvResp.getStatusCode().value());
        assertTrue(String.valueOf(csvResp.getBody()).contains("'=warn"));
    }
}
