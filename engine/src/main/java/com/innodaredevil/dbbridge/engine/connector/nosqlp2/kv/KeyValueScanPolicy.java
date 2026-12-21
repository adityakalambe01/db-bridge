package com.innodaredevil.dbbridge.engine.connector.nosqlp2.kv;

import java.util.ArrayList;
import java.util.List;

/**
 * Guards Phase 2 key-value operations against unbounded enumeration, silent key
 * collisions, and unsafe binary-payload coercion.
 */
public final class KeyValueScanPolicy {
    private KeyValueScanPolicy() {}

    public enum CollisionPolicy {
        OVERWRITE,
        REJECT_IF_EXISTS,
        MERGE_CRDT
    }

    public enum BinaryPayloadPolicy {
        RAW_BYTES,
        BASE64_ENVELOPE,
        REJECT_BINARY
    }

    public record KvScanValidationRequest(
        String profileId,
        int requestedLimit,
        boolean hasCursorOrRangeBound,
        boolean binaryPayloadPresent,
        BinaryPayloadPolicy binaryPayloadPolicy,
        CollisionPolicy collisionPolicy
    ) {}

    public record KvScanValidationResult(
        boolean allowed,
        List<String> errors,
        List<String> warnings
    ) {}

    public static KvScanValidationResult validate(KvScanValidationRequest request) {
        if (request == null || request.profileId() == null || request.profileId().isBlank()) {
            throw new IllegalArgumentException("profileId is required");
        }
        KeyValueProviderSemantics semantics = Phase2KeyValueSemantics.findById(request.profileId())
            .orElseThrow(() -> new IllegalArgumentException(
                "Unknown Phase 2 key-value profile: " + request.profileId()));

        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        if (request.requestedLimit() <= 0) {
            errors.add("Unbounded key enumeration is forbidden; specify positive requestedLimit");
        } else if (request.requestedLimit() > semantics.maxScanBatchSize()) {
            errors.add("requestedLimit " + request.requestedLimit()
                + " exceeds maxScanBatchSize " + semantics.maxScanBatchSize()
                + " for " + semantics.displayName());
        }
        if (!request.hasCursorOrRangeBound()) {
            errors.add("Cursor token or range bound is required (" + semantics.scanMode() + ")");
        }
        if (request.binaryPayloadPresent() && request.binaryPayloadPolicy() == null) {
            errors.add("Binary payload present; explicit binaryPayloadPolicy is required");
        } else if (request.binaryPayloadPresent()
            && request.binaryPayloadPolicy() == BinaryPayloadPolicy.REJECT_BINARY) {
            warnings.add("Binary payloads will be rejected per explicit policy");
        }
        if (request.collisionPolicy() == null) {
            errors.add("Explicit collisionPolicy is required (" + semantics.collisionPolicy() + ")");
        }
        if ("berkeleydb".equalsIgnoreCase(request.profileId())) {
            warnings.add("Berkeley DB requires manual AGPL-3.0 / commercial license clearance");
        }

        return new KvScanValidationResult(
            errors.isEmpty(), List.copyOf(errors), List.copyOf(warnings));
    }
}
