package com.innodaredevil.dbbridge.engine.connector.nosqlp67.ts;

/**
 * Native time-series provider semantics for NoSQL Phase 6.
 * Preserves series identity, timestamp precision, tags/labels, retention, and
 * accurately declares remote-write-only interfaces.
 */
public record TimeSeriesProviderSemantics(
    String profileId,
    String displayName,
    String seriesIdentityModel,
    String timestampPrecision,
    String retentionModel,
    String paginationModel,
    boolean remoteWriteOnly,
    boolean supportsGeneralCrud,
    int maxWindowBatch,
    String driverArtifact,
    String driverVersion,
    String driverLicense,
    String testEnvironment
) {}
