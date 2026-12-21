package com.innodaredevil.dbbridge.engine.schema;

import com.innodaredevil.dbbridge.engine.schema.TableConstraints.ForeignKey;
import com.innodaredevil.dbbridge.engine.schema.TableConstraints.Index;
import com.innodaredevil.dbbridge.engine.schema.TableConstraints.UniqueConstraint;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Validates structural invariants on a canonical {@link RelationalSchema}
 * without throwing on the first problem, so callers can report all violations.
 */
public final class SchemaValidator {
    private SchemaValidator() {
    }

    public static List<String> validate(RelationalSchema schema) {
        if (schema == null) {
            return List.of("Schema cannot be null");
        }
        List<String> errors = new ArrayList<>();
        Set<String> namespaceNames = new HashSet<>();
        Map<String, TableDefinition> tablesByKey = new HashMap<>();

        for (NamespaceDefinition namespace : schema.namespaces()) {
            if (!namespaceNames.add(namespace.name())) {
                errors.add("Duplicate namespace: " + namespace.name());
            }
            for (TableDefinition table : namespace.tables()) {
                String key = qualify(namespace.name(), table.name());
                if (tablesByKey.putIfAbsent(key, table) != null) {
                    errors.add("Duplicate table: " + key);
                }
                validateTable(namespace.name(), table, errors);
            }
        }

        for (NamespaceDefinition namespace : schema.namespaces()) {
            for (TableDefinition table : namespace.tables()) {
                String sourceKey = qualify(namespace.name(), table.name());
                for (ForeignKey fk : table.foreignKeys()) {
                    String targetNs = isBlank(fk.targetNamespace())
                        ? namespace.name() : fk.targetNamespace();
                    String targetKey = qualify(targetNs, fk.targetTable());
                    TableDefinition target = tablesByKey.get(targetKey);
                    if (target == null) {
                        errors.add("Foreign key " + fk.name() + " on " + sourceKey
                            + " references missing table " + targetKey);
                        continue;
                    }
                    for (String col : fk.targetColumns()) {
                        if (!target.hasColumn(col)) {
                            errors.add("Foreign key " + fk.name() + " on " + sourceKey
                                + " references missing target column " + targetKey + "." + col);
                        }
                    }
                }
            }
        }

        return List.copyOf(errors);
    }

    public static void assertValid(RelationalSchema schema) {
        List<String> errors = validate(schema);
        if (!errors.isEmpty()) {
            throw new IllegalArgumentException(
                "Invalid canonical schema: " + String.join("; ", errors));
        }
    }

    private static void validateTable(String namespace, TableDefinition table, List<String> errors) {
        String key = qualify(namespace, table.name());
        Set<String> columnNames = new HashSet<>();
        Set<Integer> ordinals = new HashSet<>();

        for (ColumnDefinition column : table.columns()) {
            if (!columnNames.add(column.name())) {
                errors.add("Duplicate column " + column.name() + " in table " + key);
            }
            if (!ordinals.add(column.ordinalPosition())) {
                errors.add("Duplicate ordinal " + column.ordinalPosition() + " in table " + key);
            }
        }

        if (table.primaryKey() != null) {
            checkColumnsExist(table.primaryKey().columns(), columnNames,
                "Primary key on " + key, errors);
        }

        Set<String> uniqueNames = new HashSet<>();
        for (UniqueConstraint uk : table.uniqueConstraints()) {
            if (!uniqueNames.add(uk.name())) {
                errors.add("Duplicate unique constraint " + uk.name() + " on " + key);
            }
            checkColumnsExist(uk.columns(), columnNames,
                "Unique constraint " + uk.name() + " on " + key, errors);
        }

        Set<String> fkNames = new HashSet<>();
        for (ForeignKey fk : table.foreignKeys()) {
            if (!fkNames.add(fk.name())) {
                errors.add("Duplicate foreign key " + fk.name() + " on " + key);
            }
            checkColumnsExist(fk.columns(), columnNames,
                "Foreign key " + fk.name() + " on " + key, errors);
        }

        Set<String> indexNames = new HashSet<>();
        for (Index index : table.indexes()) {
            if (!indexNames.add(index.name())) {
                errors.add("Duplicate index " + index.name() + " on " + key);
            }
            checkColumnsExist(index.columns(), columnNames,
                "Index " + index.name() + " on " + key, errors);
        }
    }

    private static void checkColumnsExist(
        List<String> columns,
        Set<String> existing,
        String context,
        List<String> errors
    ) {
        Set<String> seen = new HashSet<>();
        for (String col : columns) {
            if (!existing.contains(col)) {
                errors.add(context + " references missing column " + col);
            }
            if (!seen.add(col)) {
                errors.add(context + " repeats column " + col);
            }
        }
    }

    static String qualify(String namespace, String table) {
        return isBlank(namespace) ? table : namespace + "." + table;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
