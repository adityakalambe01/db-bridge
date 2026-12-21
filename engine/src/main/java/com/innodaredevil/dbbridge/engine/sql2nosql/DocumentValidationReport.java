package com.innodaredevil.dbbridge.engine.sql2nosql;

import java.util.List;

/**
 * Structured validation report with explicit validation levels, reference checks,
 * and bounded, CSV-safe export.
 */
public record DocumentValidationReport(
    ValidationLevel level,
    String sourceProvider,
    String targetProvider,
    boolean dryRun,
    boolean passed,
    long sourceRowCount,
    long targetDocCount,
    long missingKeys,
    long missingReferences,
    long failedDocs,
    List<String> excludedFields,
    List<String> unsupportedConstraints,
    List<String> warnings
) {
    public static final int DEFAULT_MAX_EXPORT_CHARS = 256 * 1024;

    public enum ValidationLevel {
        COUNTS_ONLY,
        KEYS_AND_COUNTS,
        FULL_REFERENCE_CHECK
    }

    public DocumentValidationReport {
        excludedFields = excludedFields == null ? List.of() : List.copyOf(excludedFields);
        unsupportedConstraints = unsupportedConstraints == null ? List.of() : List.copyOf(unsupportedConstraints);
        warnings = warnings == null ? List.of() : List.copyOf(warnings);
    }

    public String toBoundedCsv(int maxChars) {
        StringBuilder out = new StringBuilder();
        out.append("level,sourceProvider,targetProvider,dryRun,passed,sourceRowCount,targetDocCount,missingKeys,missingReferences,failedDocs\n");
        out.append(escapeCsv(level.name())).append(',')
            .append(escapeCsv(sourceProvider)).append(',')
            .append(escapeCsv(targetProvider)).append(',')
            .append(dryRun).append(',')
            .append(passed).append(',')
            .append(sourceRowCount).append(',')
            .append(targetDocCount).append(',')
            .append(missingKeys).append(',')
            .append(missingReferences).append(',')
            .append(failedDocs).append('\n');
        for (String warning : warnings) {
            String line = "warning," + escapeCsv(warning) + "\n";
            if (out.length() + line.length() > maxChars) {
                out.append("warning,\"[truncated at maxChars=").append(maxChars).append("]\"\n");
                break;
            }
            out.append(line);
        }
        return out.toString();
    }

    private static String escapeCsv(String value) {
        if (value == null) {
            return "";
        }
        String neutral = value;
        if (!neutral.isEmpty() && "=+-@".indexOf(neutral.charAt(0)) >= 0) {
            neutral = "'" + neutral;
        }
        String escaped = neutral.replace("\"", "\"\"");
        if (escaped.contains(",") || escaped.contains("\"") || escaped.contains("\n") || escaped.contains("\r")) {
            return "\"" + escaped + "\"";
        }
        return escaped;
    }
}
