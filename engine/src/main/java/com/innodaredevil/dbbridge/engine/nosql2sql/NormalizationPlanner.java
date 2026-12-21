package com.innodaredevil.dbbridge.engine.nosql2sql;

import com.innodaredevil.dbbridge.engine.nosql2sql.DocumentShapeProfile.FieldProfile;
import com.innodaredevil.dbbridge.engine.schema.ColumnDefinition;
import com.innodaredevil.dbbridge.engine.schema.ColumnType;
import com.innodaredevil.dbbridge.engine.schema.LogicalType;
import com.innodaredevil.dbbridge.engine.schema.TableConstraints.PrimaryKey;
import com.innodaredevil.dbbridge.engine.schema.TableDefinition;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Converts a persisted {@link DocumentShapeProfile} and explicit normalization strategy
 * into canonical SQL {@link TableDefinition}s while preserving source {@code _id} provenance.
 */
public final class NormalizationPlanner {
    private NormalizationPlanner() {}

    public enum Strategy {
        JSON_COLUMN,
        FLATTEN,
        CHILD_TABLE
    }

    public record NormalizationPlan(
        List<TableDefinition> tables,
        List<String> decisionRequiredPaths,
        List<String> warnings
    ) {}

    public static NormalizationPlan plan(
        DocumentShapeProfile profile,
        String targetSchema,
        String targetTable,
        Strategy nestedStrategy,
        boolean includeOverflowJsonColumn
    ) {
        List<ColumnDefinition> rootCols = new ArrayList<>();
        List<TableDefinition> childTables = new ArrayList<>();
        List<String> decisions = new ArrayList<>();
        List<String> warnings = new ArrayList<>(profile.warnings());
        int pos = 1;

        rootCols.add(ColumnDefinition.simple(
            "source_id", typeFor(LogicalType.VARCHAR, "varchar"), false, pos++));

        for (var entry : profile.fields().entrySet()) {
            String path = entry.getKey();
            if (path.equals("_id")) {
                continue;
            }
            FieldProfile fp = entry.getValue();
            boolean isNested = path.contains(".");
            if (isNested && nestedStrategy == Strategy.JSON_COLUMN) {
                continue;
            }
            if (fp.hasArrays() && nestedStrategy == Strategy.CHILD_TABLE) {
                childTables.add(buildChildTable(targetSchema, targetTable, path, fp));
                continue;
            }
            var decision = TypeInferenceLattice.infer(fp.observedTypes());
            if (decision.needsUserDecision()) {
                decisions.add(path);
            }
            if (decision.warning() != null) {
                warnings.add(path + ": " + decision.warning());
            }
            String colName = path.replace('.', '_');
            Map<String, String> meta = new LinkedHashMap<>();
            meta.put("source_path", path);
            boolean nullable = fp.nullCount() > 0 || fp.absentCount() > 0;
            rootCols.add(new ColumnDefinition(
                colName,
                typeFor(decision.inferredType(), decision.inferredType().name().toLowerCase()),
                nullable,
                null,
                ColumnDefinition.GeneratedBehavior.NONE,
                pos++,
                null,
                meta
            ));
        }

        if (includeOverflowJsonColumn || nestedStrategy == Strategy.JSON_COLUMN) {
            rootCols.add(ColumnDefinition.simple(
                "overflow_json", typeFor(LogicalType.JSON, "json"), true, pos));
        }

        TableDefinition root = new TableDefinition(
            targetSchema,
            targetTable,
            rootCols,
            new PrimaryKey("pk_" + targetTable, List.of("source_id")),
            List.of(),
            List.of(),
            List.of(),
            "Generated from document profile for " + profile.collection(),
            Map.of("source_collection", profile.collection())
        );

        List<TableDefinition> all = new ArrayList<>();
        all.add(root);
        all.addAll(childTables);
        return new NormalizationPlan(List.copyOf(all), List.copyOf(decisions), List.copyOf(warnings));
    }

    private static TableDefinition buildChildTable(
        String schema,
        String parentTable,
        String arrayPath,
        FieldProfile fp
    ) {
        String childName = parentTable + "_" + arrayPath.replace('.', '_');
        var elementDecision = TypeInferenceLattice.infer(fp.arrayElementTypes());
        List<ColumnDefinition> cols = List.of(
            ColumnDefinition.simple("parent_source_id", typeFor(LogicalType.VARCHAR, "varchar"), false, 1),
            ColumnDefinition.simple("element_index", typeFor(LogicalType.INTEGER, "integer"), false, 2),
            ColumnDefinition.simple(
                "element_value",
                typeFor(elementDecision.inferredType(), elementDecision.inferredType().name().toLowerCase()),
                true,
                3)
        );
        return new TableDefinition(
            schema,
            childName,
            cols,
            new PrimaryKey("pk_" + childName, List.of("parent_source_id", "element_index")),
            List.of(),
            List.of(),
            List.of(),
            null,
            Map.of("source_array_path", arrayPath)
        );
    }

    private static ColumnType typeFor(LogicalType logical, String nativeName) {
        return ColumnType.of(logical, nativeName);
    }
}
