package com.innodaredevil.dbbridge.engine.sql2nosql;

import com.innodaredevil.dbbridge.engine.sql2nosql.BsonValueConverter.ConvertedValue;
import com.innodaredevil.dbbridge.engine.sql2nosql.DocumentMappingSpec.FieldMapping;
import com.innodaredevil.dbbridge.engine.sql2nosql.DocumentMappingSpec.TableMapping;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bson.Document;

/**
 * Transforms a single relational row into a BSON {@link Document} using a validated
 * {@link TableMapping}, preserving deterministic IDs and reporting exclusions/warnings.
 */
public final class DocumentRowTransformer {
    private DocumentRowTransformer() {}

    public record TransformResult(
        Document document,
        List<String> excludedColumns,
        List<String> warnings
    ) {}

    public static TransformResult transform(
        TableMapping mapping,
        Map<String, Object> row,
        int maxDocumentBytes
    ) {
        Document doc = new Document();
        List<String> excluded = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        Object id = DeterministicIdGenerator.generateId(
            mapping.qualifiedSourceName(),
            mapping.sourceKeyColumns(),
            mapping.idStrategy(),
            row);
        ConvertedValue convertedId = BsonValueConverter.convert("_id", id, maxDocumentBytes);
        doc.put("_id", convertedId.value());
        if (convertedId.warning() != null) {
            warnings.add(convertedId.warning());
        }

        if (mapping.preserveSourceKeyField() && !mapping.sourceKeyColumns().isEmpty()) {
            Map<String, Object> sourceKey = new LinkedHashMap<>();
            for (String col : mapping.sourceKeyColumns()) {
                sourceKey.put(col, BsonValueConverter.convert(col, row.get(col), maxDocumentBytes).value());
            }
            doc.put("_sourceKey", new Document(sourceKey));
        }

        for (FieldMapping field : mapping.fields()) {
            if (!field.included()) {
                excluded.add(field.sourceColumn());
                continue;
            }
            Object raw = row.containsKey(field.sourceColumn())
                ? row.get(field.sourceColumn())
                : field.defaultValue();
            ConvertedValue converted = BsonValueConverter.convert(
                field.targetPath(), raw, maxDocumentBytes);
            putNestedPath(doc, field.targetPath(), converted.value());
            if (converted.warning() != null) {
                warnings.add(converted.warning());
            }
        }
        return new TransformResult(doc, List.copyOf(excluded), List.copyOf(warnings));
    }

    @SuppressWarnings("unchecked")
    private static void putNestedPath(Document root, String path, Object value) {
        String[] parts = path.split("\\.");
        Document current = root;
        for (int i = 0; i < parts.length - 1; i++) {
            String segment = parts[i];
            Object existing = current.get(segment);
            if (existing instanceof Document nested) {
                current = nested;
            } else if (existing == null) {
                Document nested = new Document();
                current.put(segment, nested);
                current = nested;
            } else {
                throw new IllegalArgumentException(
                    "Path conflict while nesting segment '" + segment + "' for path '" + path + "'");
            }
        }
        current.put(parts[parts.length - 1], value);
    }
}
