package com.innodaredevil.dbbridge.engine.connector.nosqlp2.doc;

import com.innodaredevil.dbbridge.engine.connector.nosqlprofile.NoSqlModelProfile;
import com.innodaredevil.dbbridge.engine.connector.nosqlprofile.NoSqlModelProfiles;
import java.util.ArrayList;
import java.util.List;

/**
 * Validates a document envelope against provider-specific native Phase 2 semantics.
 * Never silently drops attachments, revisions, or oversized documents.
 */
public final class DocumentEnvelopeValidator {
    private DocumentEnvelopeValidator() {}

    public enum AttachmentPolicy {
        COPY_NATIVE,
        EXTERNALIZE_REFERENCE,
        SKIP_EXPLICIT
    }

    public record DocumentValidationRequest(
        String profileId,
        String documentId,
        String expectedRevision,
        String actualRevision,
        long serializedBytes,
        boolean hasAttachments,
        AttachmentPolicy attachmentPolicy,
        String partitionKeyValue
    ) {}

    public record DocumentValidationResult(
        boolean valid,
        boolean conflict,
        List<String> errors,
        List<String> warnings
    ) {}

    public static DocumentValidationResult validate(DocumentValidationRequest request) {
        if (request == null || request.profileId() == null || request.profileId().isBlank()) {
            throw new IllegalArgumentException("profileId is required");
        }
        DocumentProviderSemantics semantics = Phase2DocumentSemantics.findById(request.profileId())
            .orElseThrow(() -> new IllegalArgumentException(
                "Unknown Phase 2 document profile: " + request.profileId()));

        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        boolean conflict = false;

        if (request.documentId() == null || request.documentId().isBlank()) {
            errors.add("Missing native document id field: " + semantics.idField());
        }
        if (request.serializedBytes() <= 0) {
            errors.add("serializedBytes must be positive");
        } else if (request.serializedBytes() > semantics.maxDocumentBytes()) {
            errors.add("Document size " + request.serializedBytes()
                + " exceeds " + semantics.displayName()
                + " limit of " + semantics.maxDocumentBytes() + " bytes");
        }
        if (request.hasAttachments() && request.attachmentPolicy() == null) {
            errors.add("Document has attachments; explicit attachmentPolicy is required ("
                + semantics.attachmentPolicy() + ")");
        } else if (request.hasAttachments() && request.attachmentPolicy() == AttachmentPolicy.SKIP_EXPLICIT) {
            warnings.add("Attachments will be skipped per explicit operator policy");
        }
        boolean requiresPartition = NoSqlModelProfiles.findById(request.profileId())
            .map(NoSqlModelProfile::requiresPartitionKey)
            .orElse(false);
        if (requiresPartition
            && (request.partitionKeyValue() == null || request.partitionKeyValue().isBlank())) {
            errors.add("Partition/shard key value is required for " + semantics.displayName());
        }
        boolean hasExpected = request.expectedRevision() != null && !request.expectedRevision().isBlank();
        boolean hasActual = request.actualRevision() != null && !request.actualRevision().isBlank();
        if (hasExpected && semantics.revisionField().startsWith("none")) {
            warnings.add(semantics.displayName()
                + " has no native server-side revision field; optimistic concurrency must be app-managed");
        } else if (hasExpected && !hasActual) {
            conflict = true;
            errors.add("Missing actual revision on " + semantics.revisionField()
                + " while expectedRevision " + request.expectedRevision() + " was supplied");
        } else if (hasExpected && !request.expectedRevision().equals(request.actualRevision())) {
            conflict = true;
            errors.add("Revision conflict on " + semantics.revisionField()
                + ": expected " + request.expectedRevision()
                + " but found " + request.actualRevision());
        }

        return new DocumentValidationResult(
            errors.isEmpty(), conflict, List.copyOf(errors), List.copyOf(warnings));
    }
}
