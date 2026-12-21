package com.innodaredevil.dbbridge.engine.connector.nosqlp2.doc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.nosqlp2.doc.DocumentEnvelopeValidator.AttachmentPolicy;
import com.innodaredevil.dbbridge.engine.connector.nosqlp2.doc.DocumentEnvelopeValidator.DocumentValidationRequest;
import org.junit.jupiter.api.Test;

class Phase2DocumentSemanticsTest {
    @Test
    void publishesAllIndependentDocumentProfilesWithLicensesAndEnvironments() {
        assertEquals(7, Phase2DocumentSemantics.all().size());
        assertTrue(Phase2DocumentSemantics.findById("arangodb-doc").isPresent());
        assertTrue(Phase2DocumentSemantics.findById("ravendb").isPresent());
        assertTrue(Phase2DocumentSemantics.findById("documentdb").isPresent());
        assertTrue(Phase2DocumentSemantics.findById("cosmosdb-nosql").isPresent());
        assertTrue(Phase2DocumentSemantics.findById("cosmosdb-mongo").isPresent());
        assertTrue(Phase2DocumentSemantics.findById("firestore").isPresent());
        assertTrue(Phase2DocumentSemantics.findById("datastore").isPresent());

        for (DocumentProviderSemantics p : Phase2DocumentSemantics.all()) {
            assertFalse(p.driverArtifact().isBlank());
            assertFalse(p.driverLicense().isBlank());
            assertFalse(p.testEnvironment().isBlank());
            assertFalse(p.requiredConnectionSettings().isEmpty());
        }
    }

    @Test
    void rejectsOversizedDocumentsAndMissingAttachmentPolicy() {
        var oversized = DocumentEnvelopeValidator.validate(new DocumentValidationRequest(
            "firestore", "users/1", "t1", "t1", 2L * 1024 * 1024, false, null, null));
        assertFalse(oversized.valid());
        assertTrue(oversized.errors().stream().anyMatch(e -> e.contains("exceeds")));

        var attachment = DocumentEnvelopeValidator.validate(new DocumentValidationRequest(
            "ravendb", "orders/1", "cv-1", "cv-1", 512, true, null, null));
        assertFalse(attachment.valid());
        assertTrue(attachment.errors().stream().anyMatch(e -> e.contains("attachmentPolicy")));

        var skipExplicit = DocumentEnvelopeValidator.validate(new DocumentValidationRequest(
            "ravendb", "orders/1", "cv-1", "cv-1", 512, true, AttachmentPolicy.SKIP_EXPLICIT, null));
        assertTrue(skipExplicit.valid());
        assertFalse(skipExplicit.warnings().isEmpty());
    }

    @Test
    void detectsRevisionConflictsAndRequiresCosmosPartitionKey() {
        var conflict = DocumentEnvelopeValidator.validate(new DocumentValidationRequest(
            "arangodb-doc", "doc-1", "rev-1", "rev-2", 256, false, null, null));
        assertFalse(conflict.valid());
        assertTrue(conflict.conflict());

        var missingPartition = DocumentEnvelopeValidator.validate(new DocumentValidationRequest(
            "cosmosdb-nosql", "item-1", "etag-1", "etag-1", 256, false, null, ""));
        assertFalse(missingPartition.valid());
        assertTrue(missingPartition.errors().stream().anyMatch(e -> e.contains("Partition")));
    }
}
