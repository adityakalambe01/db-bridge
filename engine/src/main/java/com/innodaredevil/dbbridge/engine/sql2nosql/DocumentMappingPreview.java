package com.innodaredevil.dbbridge.engine.sql2nosql;

import com.innodaredevil.dbbridge.engine.schema.ColumnDefinition;
import com.innodaredevil.dbbridge.engine.schema.RelationalSchema;
import com.innodaredevil.dbbridge.engine.schema.TableDefinition;
import com.innodaredevil.dbbridge.engine.sql2nosql.DocumentMappingSpec.FieldMapping;
import com.innodaredevil.dbbridge.engine.sql2nosql.DocumentMappingSpec.TableMapping;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Schema-aware preview and compatibility check for a {@link DocumentMappingSpec}
 * against a source {@link RelationalSchema}. Produces warnings, excluded columns,
 * unmapped columns, relationship plan, and read/write order without performing writes.
 */
public record DocumentMappingPreview(
    int mappingVersion,
    boolean compatible,
    boolean readyToExecute,
    List<String> errors,
    List<String> warnings,
    List<TablePreview> tables,
    RelationshipPlanner.RelationshipPlan relationshipPlan,
    List<String> writeOrder
) {
    public record TablePreview(
        String sourceTable,
        String targetCollection,
        List<String> excludedColumns,
        List<String> unmappedColumns,
        long estimatedMaxBytesPerDoc
    ) {}

    public static DocumentMappingPreview build(RelationalSchema schema, DocumentMappingSpec spec) {
        if (schema == null || spec == null) {
            throw new IllegalArgumentException("schema and spec are required");
        }
        Map<String, TableDefinition> tablesByName = new HashMap<>();
        for (TableDefinition table : schema.allTables()) {
            tablesByName.put(table.qualifiedName(), table);
        }

        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        List<TablePreview> tablePreviews = new ArrayList<>();

        for (TableMapping tm : spec.tables()) {
            TableDefinition source = tablesByName.get(tm.qualifiedSourceName());
            if (source == null) {
                errors.add("Mapped source table not found in schema: " + tm.qualifiedSourceName());
                continue;
            }
            Set<String> sourceCols = new HashSet<>();
            for (ColumnDefinition col : source.columns()) {
                sourceCols.add(col.name());
            }
            Set<String> mappedCols = new HashSet<>();
            for (FieldMapping fm : tm.fields()) {
                if (!sourceCols.contains(fm.sourceColumn())) {
                    errors.add("Mapped column '" + fm.sourceColumn()
                        + "' not found on table " + tm.qualifiedSourceName());
                }
                mappedCols.add(fm.sourceColumn());
            }
            for (String keyCol : tm.sourceKeyColumns()) {
                if (!sourceCols.contains(keyCol)) {
                    errors.add("Key column '" + keyCol
                        + "' not found on table " + tm.qualifiedSourceName());
                }
            }
            List<String> excluded = tm.excludedColumns();
            if (!excluded.isEmpty()) {
                warnings.add("Table '" + tm.qualifiedSourceName()
                    + "' explicitly excludes columns: " + String.join(", ", excluded));
            }
            List<String> unmapped = sourceCols.stream()
                .filter(c -> !mappedCols.contains(c))
                .sorted()
                .toList();
            if (!unmapped.isEmpty()) {
                warnings.add("Table '" + tm.qualifiedSourceName()
                    + "' has unmapped columns (decision required): " + String.join(", ", unmapped));
            }
            long estimatedBytes = estimateRowBytes(source);
            if (estimatedBytes > spec.maxDocumentBytes()) {
                warnings.add("Table '" + tm.qualifiedSourceName()
                    + "' estimated document size (" + estimatedBytes
                    + " bytes) exceeds maxDocumentBytes (" + spec.maxDocumentBytes() + ")");
            }
            tablePreviews.add(new TablePreview(
                tm.qualifiedSourceName(), tm.targetCollection(), excluded, unmapped, estimatedBytes));
        }

        var relPlan = RelationshipPlanner.plan(schema, spec);
        warnings.addAll(relPlan.warnings());
        if (!relPlan.unresolvedRelationships().isEmpty()) {
            warnings.add("Unresolved relationships require explicit policy: "
                + String.join(", ", relPlan.unresolvedRelationships()));
        }
        if (!relPlan.cycles().isEmpty()) {
            errors.add("Embedding cycles detected: " + String.join("; ", relPlan.cycles()));
        }
        List<String> writeOrder = new ArrayList<>(relPlan.readOrder());
        java.util.Collections.reverse(writeOrder);

        boolean compatible = errors.isEmpty();
        boolean ready = compatible && relPlan.readyToExecute();
        return new DocumentMappingPreview(
            spec.version(), compatible, ready,
            List.copyOf(errors), List.copyOf(warnings), List.copyOf(tablePreviews),
            relPlan, List.copyOf(writeOrder));
    }

    private static long estimateRowBytes(TableDefinition table) {
        long estimate = 64L;
        for (ColumnDefinition col : table.columns()) {
            Integer len = col.type().length();
            estimate += (len != null && len > 0) ? Math.min(len, 4096) : 64L;
        }
        return estimate;
    }
}
