package com.innodaredevil.dbbridge.engine.validation;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.util.List;

/**
 * Structured migration validation report with deterministic JSON and CSV export.
 */
public record MigrationValidationReport(
    String sourceProvider,
    String targetProvider,
    boolean dryRun,
    boolean passed,
    List<EntityCheck> entities,
    List<String> warnings
) {
    private static final ObjectMapper MAPPER = JsonMapper.builder()
        .configure(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY, true)
        .configure(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS, true)
        .build();

    public MigrationValidationReport {
        entities = entities == null ? List.of() : List.copyOf(entities);
        warnings = warnings == null ? List.of() : List.copyOf(warnings);
    }

    public record EntityCheck(
        String entityKey,
        long sourceCount,
        long targetCount,
        long missingKeys,
        long extraKeys,
        boolean matched
    ) {
        public static EntityCheck ofCounts(String entityKey, long sourceCount, long targetCount) {
            return new EntityCheck(
                entityKey, sourceCount, targetCount, 0L, 0L, sourceCount == targetCount);
        }
    }

    public String toJson() {
        try {
            return MAPPER.writeValueAsString(this);
        } catch (JsonProcessingException error) {
            throw new IllegalStateException("Failed to serialize validation report", error);
        }
    }

    public String toCsv() {
        StringBuilder out = new StringBuilder();
        out.append("entityKey,sourceCount,targetCount,missingKeys,extraKeys,matched\n");
        for (EntityCheck check : entities) {
            out.append(escapeCsv(check.entityKey())).append(',')
                .append(check.sourceCount()).append(',')
                .append(check.targetCount()).append(',')
                .append(check.missingKeys()).append(',')
                .append(check.extraKeys()).append(',')
                .append(check.matched()).append('\n');
        }
        return out.toString();
    }

    public String warningsCsv() {
        StringBuilder out = new StringBuilder();
        out.append("index,warning\n");
        for (int i = 0; i < warnings.size(); i++) {
            out.append(i + 1).append(',').append(escapeCsv(warnings.get(i))).append('\n');
        }
        return out.toString();
    }

    private static String escapeCsv(String value) {
        if (value == null) {
            return "";
        }
        String escaped = value.replace("\"", "\"\"");
        if (escaped.contains(",") || escaped.contains("\"") || escaped.contains("\n")) {
            return "\"" + escaped + "\"";
        }
        return escaped;
    }
}
