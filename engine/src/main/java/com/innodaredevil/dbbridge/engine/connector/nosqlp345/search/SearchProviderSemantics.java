package com.innodaredevil.dbbridge.engine.connector.nosqlp345.search;

/**
 * Native search/analytics provider semantics for NoSQL Phase 5.
 * Distinguishes source documents from derived index mappings, analyzers, and aliases.
 */
public record SearchProviderSemantics(
    String profileId,
    String displayName,
    String indexSchemaModel,
    String paginationModel,
    boolean supportsAliasesOrAtomicSwap,
    boolean canReconstructUnstoredFields,
    String coordinatedSqlProfile,
    String driverArtifact,
    String driverVersion,
    String driverLicense,
    String testEnvironment
) {}
