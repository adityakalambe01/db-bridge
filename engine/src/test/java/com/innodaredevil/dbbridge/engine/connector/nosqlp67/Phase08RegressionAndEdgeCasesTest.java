package com.innodaredevil.dbbridge.engine.connector.nosqlp67;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.connector.ConnectorCapabilities;
import com.innodaredevil.dbbridge.engine.connector.nosqlp2.doc.DocumentEnvelopeValidator;
import com.innodaredevil.dbbridge.engine.connector.nosqlp2.doc.DocumentEnvelopeValidator.DocumentValidationRequest;
import com.innodaredevil.dbbridge.engine.connector.nosqlp345.graph.GraphTransferValidator;
import com.innodaredevil.dbbridge.engine.connector.nosqlp345.search.SearchIndexPlanValidator;
import com.innodaredevil.dbbridge.engine.connector.nosqlp345.search.SearchIndexPlanValidator.SearchPlanRequest;
import com.innodaredevil.dbbridge.engine.connector.nosqlp345.wide.WideColumnScanGuard;
import com.innodaredevil.dbbridge.engine.connector.nosqlp67.ts.TimeSeriesTransferValidator;
import com.innodaredevil.dbbridge.engine.connector.nosqlp67.ts.TimeSeriesTransferValidator.TimeSeriesTransferRequest;
import com.innodaredevil.dbbridge.engine.connector.nosqlp67.vector.VectorTransferValidator;
import com.innodaredevil.dbbridge.engine.connector.nosqlp67.vector.VectorTransferValidator.VectorTransferRequest;
import com.innodaredevil.dbbridge.engine.planning.NoSqlPairCompatibilityPlanner;
import com.innodaredevil.dbbridge.engine.planning.SqlPairCompatibilityPlanner.PairStatus;
import java.util.Set;
import org.junit.jupiter.api.Test;

class Phase08RegressionAndEdgeCasesTest {
    private static final ConnectorCapabilities FULL = new ConnectorCapabilities(
        true, true, true, true, false, false, true, true, true, true);

    @Test
    void rejectsNullRequestsWithIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () -> GraphTransferValidator.validate(null));
        assertThrows(IllegalArgumentException.class, () -> WideColumnScanGuard.evaluate(null));
        assertThrows(IllegalArgumentException.class, () -> SearchIndexPlanValidator.validate(null));
        assertThrows(IllegalArgumentException.class, () -> TimeSeriesTransferValidator.validate(null));
        assertThrows(IllegalArgumentException.class, () -> VectorTransferValidator.validate(null));
    }

    @Test
    void rejectsBlankVectorMetricsAndNormalizesAliases() {
        var blank = VectorTransferValidator.validate(new VectorTransferRequest(
            "milvus", "qdrant", 128, 128, "   ", "   ", false, false));
        assertFalse(blank.allowed());

        var aliasMatch = VectorTransferValidator.validate(new VectorTransferRequest(
            "milvus", "qdrant", 128, 128, "L2", "Euclid", false, false));
        assertTrue(aliasMatch.allowed());

        var dotMatch = VectorTransferValidator.validate(new VectorTransferRequest(
            "qdrant", "pinecone", 128, 128, "Dot", "dotproduct", false, false));
        assertTrue(dotMatch.allowed());
    }

    @Test
    void handlesTimeSeriesPrecisionSetsAndCoordinatedSearchSqlWarning() {
        var nsSupported = TimeSeriesTransferValidator.validate(new TimeSeriesTransferRequest(
            "influxdb", "tdengine", true, 500, false, true));
        assertTrue(nsSupported.allowed());

        var druidWarn = SearchIndexPlanValidator.validate(new SearchPlanRequest(
            "druid-search", "opensearch", true, true, false, false));
        assertTrue(druidWarn.allowed());
        assertTrue(druidWarn.warnings().stream().anyMatch(w -> w.contains("SQL profile: druid")));
    }

    @Test
    void handlesAsymmetricDocumentRevisionsAndUnknownPlannerProfiles() {
        var missingActual = DocumentEnvelopeValidator.validate(new DocumentValidationRequest(
            "arangodb-doc", "k1", "rev-1", "", 128, false, null, null));
        assertFalse(missingActual.valid());
        assertTrue(missingActual.conflict());

        var noServerRev = DocumentEnvelopeValidator.validate(new DocumentValidationRequest(
            "documentdb", "id1", "app-rev-1", null, 128, false, null, null));
        assertTrue(noServerRev.valid());
        assertTrue(noServerRev.warnings().stream().anyMatch(w -> w.contains("no native server-side revision")));

        var unknownPair = NoSqlPairCompatibilityPlanner.evaluate(
            "mystery-source", FULL, "mystery-target", FULL, Set.of());
        assertEquals(PairStatus.REQUIRES_USER_DECISION, unknownPair.status());
        assertTrue(unknownPair.requiredPolicies().contains("unknown_provider_profile_ack"));
    }
}
