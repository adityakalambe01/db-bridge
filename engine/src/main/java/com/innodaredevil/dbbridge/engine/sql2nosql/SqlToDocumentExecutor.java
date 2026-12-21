package com.innodaredevil.dbbridge.engine.sql2nosql;

import com.innodaredevil.dbbridge.engine.sql2nosql.DocumentMappingSpec.TableMapping;
import com.innodaredevil.dbbridge.engine.validation.MigrationValidationReport;
import com.innodaredevil.dbbridge.engine.validation.MigrationValidationReport.EntityCheck;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.bson.Document;

/**
 * Bounded streaming executor for SQL-to-document migrations.
 * Supports dry-run previews, batch-level partial failure reporting, and validation output.
 */
public final class SqlToDocumentExecutor {
    private SqlToDocumentExecutor() {}

    @FunctionalInterface
    public interface DocumentBatchWriter {
        BulkWriteOutcome writeBatch(String collection, List<Document> documents);
    }

    public record ExecutionResult(
        long rowsRead,
        long docsSucceeded,
        long docsSkipped,
        long docsFailed,
        long docsRetriable,
        boolean dryRun,
        List<Document> previewSample,
        List<String> excludedColumns,
        List<String> warnings,
        MigrationValidationReport validationReport
    ) {}

    public static ExecutionResult executeTable(
        String sourceProvider,
        String targetProvider,
        TableMapping mapping,
        Iterable<Map<String, Object>> sourceRows,
        DocumentBatchWriter writer,
        int batchSize,
        int maxDocumentBytes,
        boolean dryRun,
        int maxPreviewDocs
    ) {
        if (batchSize <= 0) {
            throw new IllegalArgumentException("batchSize must be >= 1");
        }
        List<Document> batch = new ArrayList<>(batchSize);
        List<Document> preview = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        long rowsRead = 0;
        long succeeded = 0;
        long skipped = 0;
        long failed = 0;
        long retriable = 0;

        for (Map<String, Object> row : sourceRows) {
            rowsRead++;
            var transformed = DocumentRowTransformer.transform(mapping, row, maxDocumentBytes);
            warnings.addAll(transformed.warnings());
            if (preview.size() < maxPreviewDocs) {
                preview.add(transformed.document());
            }
            if (!dryRun) {
                batch.add(transformed.document());
                if (batch.size() >= batchSize) {
                    var out = writer.writeBatch(mapping.targetCollection(), List.copyOf(batch));
                    succeeded += out.succeeded();
                    skipped += out.skipped();
                    failed += out.failed();
                    retriable += out.retriable();
                    batch.clear();
                }
            }
        }
        if (!dryRun && !batch.isEmpty()) {
            var out = writer.writeBatch(mapping.targetCollection(), List.copyOf(batch));
            succeeded += out.succeeded();
            skipped += out.skipped();
            failed += out.failed();
            retriable += out.retriable();
        }

        boolean matched = dryRun ? true : (succeeded + skipped == rowsRead && failed == 0 && retriable == 0);
        var check = new EntityCheck(
            mapping.qualifiedSourceName() + "->" + mapping.targetCollection(),
            rowsRead,
            dryRun ? 0L : succeeded,
            Math.max(0L, rowsRead - succeeded - skipped),
            0L,
            matched
        );
        var report = new MigrationValidationReport(
            sourceProvider, targetProvider, dryRun, matched, List.of(check), List.copyOf(warnings));
        return new ExecutionResult(
            rowsRead, succeeded, skipped, failed, retriable, dryRun,
            List.copyOf(preview), mapping.excludedColumns(), List.copyOf(warnings), report);
    }
}
