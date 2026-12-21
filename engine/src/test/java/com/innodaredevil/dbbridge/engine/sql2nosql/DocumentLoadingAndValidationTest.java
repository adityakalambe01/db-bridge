package com.innodaredevil.dbbridge.engine.sql2nosql;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.sql2nosql.DocumentMappingSpec.DuplicatePolicy;
import com.innodaredevil.dbbridge.engine.sql2nosql.DocumentValidationReport.ValidationLevel;
import com.mongodb.MongoBulkWriteException;
import com.mongodb.ServerAddress;
import com.mongodb.bulk.BulkWriteError;
import com.mongodb.bulk.BulkWriteResult;
import com.mongodb.client.model.InsertOneModel;
import com.mongodb.client.model.ReplaceOneModel;
import java.util.List;
import org.bson.BsonDocument;
import org.bson.Document;
import org.junit.jupiter.api.Test;

class DocumentLoadingAndValidationTest {
    @Test
    void buildsUpsertAndInsertModelsAccordingToDuplicatePolicy() {
        List<Document> docs = List.of(new Document("_id", "1").append("v", "a"));
        assertTrue(MongoBulkDocumentWriter.buildModels(docs, DuplicatePolicy.UPSERT).get(0) instanceof ReplaceOneModel<?>);
        assertTrue(MongoBulkDocumentWriter.buildModels(docs, DuplicatePolicy.SKIP).get(0) instanceof InsertOneModel<?>);
        assertTrue(MongoBulkDocumentWriter.buildModels(docs, DuplicatePolicy.FAIL).get(0) instanceof InsertOneModel<?>);
    }

    @Test
    void parsesPartialBulkFailuresAndRedactsRowValues() {
        List<Document> docs = List.of(
            new Document("_id", "id-1").append("secret", "do-not-leak-1"),
            new Document("_id", "id-2").append("secret", "do-not-leak-2"),
            new Document("_id", "id-3").append("secret", "do-not-leak-3"));
        BulkWriteResult partialResult = BulkWriteResult.acknowledged(1, 0, 0, 0, List.of(), List.of());
        List<BulkWriteError> errors = List.of(
            new BulkWriteError(11000, "E11000 dup secret=do-not-leak-2", new BsonDocument(), 1),
            new BulkWriteError(10107, "NotWritablePrimary do-not-leak-3", new BsonDocument(), 2));
        MongoBulkWriteException ex = new MongoBulkWriteException(
            partialResult, errors, null, new ServerAddress("localhost", 27017), java.util.Set.of());

        BulkWriteOutcome skipOutcome = MongoBulkDocumentWriter.parseBulkException(docs, DuplicatePolicy.SKIP, ex);
        assertEquals(3, skipOutcome.attempted());
        assertEquals(1, skipOutcome.succeeded());
        assertEquals(1, skipOutcome.skipped());
        assertEquals(0, skipOutcome.failed());
        assertEquals(1, skipOutcome.retriable());
        assertFalse(skipOutcome.fullySucceeded());
        assertTrue(skipOutcome.partiallySucceeded());
        assertFalse(skipOutcome.failures().get(0).reason().contains("do-not-leak"));

        BulkWriteOutcome failOutcome = MongoBulkDocumentWriter.parseBulkException(docs, DuplicatePolicy.FAIL, ex);
        assertEquals(1, failOutcome.failed());
        assertEquals(1, failOutcome.retriable());
        assertFalse(failOutcome.failures().get(0).reason().contains("do-not-leak"));
    }

    @Test
    void enforcesSizeLimitsAndCooperativeCancellation() {
        byte[] tooLarge = new byte[1024];
        assertThrows(IllegalArgumentException.class,
            () -> BsonValueConverter.convert("blob", tooLarge, 512));

        BulkWriteCancellation token = new BulkWriteCancellation();
        assertFalse(token.isCancelled());
        token.cancel();
        assertTrue(token.isCancelled());
    }

    @Test
    void exportsValidationReportWithCsvEscapingAndBounds() {
        DocumentValidationReport report = new DocumentValidationReport(
            ValidationLevel.FULL_REFERENCE_CHECK,
            "postgresql",
            "mongodb",
            false,
            false,
            100,
            98,
            2,
            1,
            1,
            List.of("ssn"),
            List.of("CHECK(amount > 0)"),
            List.of("=cmd|' /C calc'!A0", "Second, \"quoted\" warning", "Third warning to trigger truncation"));

        String csv = report.toBoundedCsv(220);
        assertTrue(csv.contains("'=cmd"));
        assertTrue(csv.contains("truncated at maxChars=220"));
    }
}
