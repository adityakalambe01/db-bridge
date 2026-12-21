package com.innodaredevil.dbbridge.engine.nosql2nosql;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Versioned configuration for MongoDB document-to-document copy jobs.
 */
public record DocumentCopyConfig(
    int version,
    String sourceDatabase,
    String targetDatabase,
    List<CollectionCopyRule> collections,
    CollisionPolicy collisionPolicy,
    boolean copyIndexes,
    boolean copyValidators,
    boolean copyCollectionOptions,
    int batchSize
) {
    public static final int CURRENT_VERSION = 1;
    public static final int MAX_BATCH_SIZE = 10_000;

    public DocumentCopyConfig {
        if (version < 1) {
            throw new IllegalArgumentException("Copy config version must be >= 1");
        }
        if (sourceDatabase == null || sourceDatabase.isBlank()) {
            throw new IllegalArgumentException("sourceDatabase is required");
        }
        if (targetDatabase == null || targetDatabase.isBlank()) {
            throw new IllegalArgumentException("targetDatabase is required");
        }
        if (batchSize <= 0 || batchSize > MAX_BATCH_SIZE) {
            throw new IllegalArgumentException("batchSize must be between 1 and " + MAX_BATCH_SIZE);
        }
        collisionPolicy = collisionPolicy == null ? CollisionPolicy.UPSERT : collisionPolicy;
        collections = collections == null ? List.of() : List.copyOf(collections);
        validateRules(collections);
    }

    public enum CollisionPolicy {
        FAIL,
        SKIP,
        UPSERT,
        REPLACE
    }

    public record CollectionCopyRule(
        String sourceCollection,
        String targetCollection,
        boolean included,
        String filterJson
    ) {
        public CollectionCopyRule {
            if (sourceCollection == null || sourceCollection.isBlank()) {
                throw new IllegalArgumentException("sourceCollection is required");
            }
            if (included && (targetCollection == null || targetCollection.isBlank())) {
                throw new IllegalArgumentException("targetCollection is required when included");
            }
        }
    }

    public List<String> skippedSourceOnlyMetadata() {
        List<String> skipped = new java.util.ArrayList<>();
        if (!copyIndexes) skipped.add("indexes");
        if (!copyValidators) skipped.add("validators");
        if (!copyCollectionOptions) skipped.add("collectionOptions");
        return List.copyOf(skipped);
    }

    private static void validateRules(List<CollectionCopyRule> rules) {
        Set<String> sources = new HashSet<>();
        Set<String> targets = new HashSet<>();
        for (CollectionCopyRule rule : rules) {
            if (!sources.add(rule.sourceCollection())) {
                throw new IllegalArgumentException("Duplicate source collection: " + rule.sourceCollection());
            }
            if (rule.included() && !targets.add(rule.targetCollection())) {
                throw new IllegalArgumentException("Target collection collision: " + rule.targetCollection());
            }
        }
    }
}
