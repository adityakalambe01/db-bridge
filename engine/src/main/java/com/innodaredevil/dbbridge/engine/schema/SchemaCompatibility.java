package com.innodaredevil.dbbridge.engine.schema;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Compatibility rules for comparing stored canonical schema snapshots.
 */
public final class SchemaCompatibility {
    private SchemaCompatibility() {
    }

    public record Report(boolean compatible, List<String> breakingChanges, List<String> warnings) {
        public Report {
            breakingChanges = List.copyOf(breakingChanges);
            warnings = List.copyOf(warnings);
        }
    }

    public static boolean isVersionSupported(int schemaVersion) {
        return schemaVersion == RelationalSchema.CURRENT_VERSION;
    }

    public static Report compareSnapshots(RelationalSchema previous, RelationalSchema next) {
        List<String> breaking = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        if (previous.schemaVersion() != next.schemaVersion()) {
            breaking.add("Schema format version changed from "
                + previous.schemaVersion() + " to " + next.schemaVersion());
            return new Report(false, breaking, warnings);
        }

        Map<String, TableDefinition> nextTables = indexTables(next);
        for (TableDefinition oldTable : previous.allTables()) {
            String key = oldTable.qualifiedName();
            TableDefinition newTable = nextTables.remove(key);
            if (newTable == null) {
                breaking.add("Table removed: " + key);
                continue;
            }
            compareTables(key, oldTable, newTable, breaking, warnings);
        }

        for (String addedTable : nextTables.keySet()) {
            warnings.add("Table added: " + addedTable);
        }

        return new Report(breaking.isEmpty(), breaking, warnings);
    }

    private static void compareTables(
        String key,
        TableDefinition oldTable,
        TableDefinition newTable,
        List<String> breaking,
        List<String> warnings
    ) {
        Map<String, ColumnDefinition> nextCols = new HashMap<>();
        for (ColumnDefinition col : newTable.columns()) {
            nextCols.put(col.name(), col);
        }

        for (ColumnDefinition oldCol : oldTable.columns()) {
            ColumnDefinition newCol = nextCols.remove(oldCol.name());
            if (newCol == null) {
                breaking.add("Column removed: " + key + "." + oldCol.name());
                continue;
            }
            if (oldCol.type().logicalType() != newCol.type().logicalType()) {
                breaking.add("Column logical type changed: " + key + "." + oldCol.name()
                    + " (" + oldCol.type().logicalType() + " -> "
                    + newCol.type().logicalType() + ")");
            }
            if (oldCol.nullable() && !newCol.nullable()) {
                breaking.add("Column became NOT NULL: " + key + "." + oldCol.name());
            }
        }

        for (ColumnDefinition addedCol : nextCols.values()) {
            if (!addedCol.nullable() && addedCol.defaultExpression() == null) {
                breaking.add("Required column added without default: " + key + "." + addedCol.name());
            } else {
                warnings.add("Column added: " + key + "." + addedCol.name());
            }
        }
    }

    private static Map<String, TableDefinition> indexTables(RelationalSchema schema) {
        Map<String, TableDefinition> map = new HashMap<>();
        for (TableDefinition table : schema.allTables()) {
            map.put(table.qualifiedName(), table);
        }
        return map;
    }
}
