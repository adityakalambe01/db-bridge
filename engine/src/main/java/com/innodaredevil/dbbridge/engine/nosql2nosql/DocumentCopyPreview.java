package com.innodaredevil.dbbridge.engine.nosql2nosql;

import com.innodaredevil.dbbridge.engine.nosql2nosql.DocumentCopyConfig.CollectionCopyRule;
import com.innodaredevil.dbbridge.engine.nosql2nosql.DocumentCopyConfig.CollisionPolicy;
import java.util.ArrayList;
import java.util.List;

/**
 * Preview model for MongoDB document-to-document copy jobs showing target collections,
 * overwrite behavior, skipped source-only metadata, and consistency notes.
 */
public record DocumentCopyPreview(
    int version,
    String sourceDatabase,
    String targetDatabase,
    CollisionPolicy collisionPolicy,
    int batchSize,
    List<CollectionTarget> targets,
    List<String> skippedMetadata,
    List<String> warnings
) {
    public record CollectionTarget(
        String sourceCollection,
        String targetCollection,
        boolean filtered
    ) {}

    public static DocumentCopyPreview build(DocumentCopyConfig config) {
        List<CollectionTarget> targets = new ArrayList<>();
        for (CollectionCopyRule rule : config.collections()) {
            if (!rule.included()) {
                continue;
            }
            boolean filtered = rule.filterJson() != null && !rule.filterJson().isBlank();
            targets.add(new CollectionTarget(rule.sourceCollection(), rule.targetCollection(), filtered));
        }
        List<String> skipped = config.skippedSourceOnlyMetadata();
        List<String> warnings = new ArrayList<>();
        warnings.add("Cursor ordered by _id provides weak point-in-time consistency under concurrent writes");
        if (!skipped.isEmpty()) {
            warnings.add("Source-only metadata not copied: " + String.join(", ", skipped));
        }
        return new DocumentCopyPreview(
            config.version(), config.sourceDatabase(), config.targetDatabase(),
            config.collisionPolicy(), config.batchSize(),
            List.copyOf(targets), skipped, List.copyOf(warnings));
    }
}
