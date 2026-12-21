package com.innodaredevil.dbbridge.engine.connector.nosqlp67.vector;

/**
 * Retained vector-database candidate semantics (separate from supplied NoSQL Phases 1–7).
 * Migrations must never invoke external embedding services or regenerate customer vectors.
 */
public record VectorProviderSemantics(
    String profileId,
    String displayName,
    boolean supportsDenseAndSparse,
    String metricModel,
    String namespaceModel,
    String indexConfigModel,
    String paginationModel,
    String driverArtifact,
    String driverVersion,
    String driverLicense,
    String testEnvironment
) {}
