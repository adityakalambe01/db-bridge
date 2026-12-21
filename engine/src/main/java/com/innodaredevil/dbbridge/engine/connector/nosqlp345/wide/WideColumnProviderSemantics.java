package com.innodaredevil.dbbridge.engine.connector.nosqlp345.wide;

/**
 * Native wide-column/distributed provider semantics for NoSQL Phase 4.
 * Requires partition-aware query policies and forbids unrestricted full scans by default.
 */
public record WideColumnProviderSemantics(
    String profileId,
    String displayName,
    String keyModel,
    String versioningModel,
    String ttlModel,
    String consistencyModel,
    String pagingModel,
    boolean allowsDefaultFullScan,
    boolean evaluationOnly,
    int maxScanBatch,
    String driverArtifact,
    String driverVersion,
    String driverLicense,
    String testEnvironment
) {}
