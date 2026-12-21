package com.innodaredevil.dbbridge.engine.schema;

import com.innodaredevil.dbbridge.engine.schema.TableConstraints.ForeignKey;
import com.innodaredevil.dbbridge.engine.schema.TableConstraints.Index;
import com.innodaredevil.dbbridge.engine.schema.TableConstraints.PrimaryKey;
import com.innodaredevil.dbbridge.engine.schema.TableConstraints.UniqueConstraint;
import java.util.List;
import java.util.Map;

/**
 * Immutable canonical relational table definition.
 */
public record TableDefinition(
    String namespace,
    String name,
    List<ColumnDefinition> columns,
    PrimaryKey primaryKey,
    List<UniqueConstraint> uniqueConstraints,
    List<ForeignKey> foreignKeys,
    List<Index> indexes,
    String comment,
    Map<String, String> vendorMetadata
) {
    public TableDefinition {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Table name is required");
        }
        columns = columns == null ? List.of() : List.copyOf(columns);
        uniqueConstraints = uniqueConstraints == null ? List.of() : List.copyOf(uniqueConstraints);
        foreignKeys = foreignKeys == null ? List.of() : List.copyOf(foreignKeys);
        indexes = indexes == null ? List.of() : List.copyOf(indexes);
        vendorMetadata = ColumnType.sortedCopy(vendorMetadata);
    }

    public String qualifiedName() {
        return (namespace == null || namespace.isBlank()) ? name : namespace + "." + name;
    }

    public boolean hasColumn(String columnName) {
        return columns.stream().anyMatch(col -> col.name().equals(columnName));
    }
}
