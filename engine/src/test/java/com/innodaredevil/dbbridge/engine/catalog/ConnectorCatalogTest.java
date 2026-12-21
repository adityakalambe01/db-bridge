package com.innodaredevil.dbbridge.engine.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.catalog.CatalogEntry.SupportStatus;
import com.innodaredevil.dbbridge.engine.connector.ConnectorFamily;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ConnectorCatalogTest {
    @Test
    void allCatalogIdsAreUniqueAndHaveRationales() {
        Set<String> seen = new HashSet<>();
        for (CatalogEntry entry : ConnectorCatalog.all()) {
            assertTrue(seen.add(entry.id()), "Duplicate catalog id: " + entry.id());
            assertFalse(entry.rationale().isBlank(), "Missing rationale for: " + entry.id());
            assertFalse(entry.displayName().isBlank(), "Missing displayName for: " + entry.id());
        }
        assertTrue(ConnectorCatalog.all().size() >= 80);
    }

    @Test
    void coversEveryConnectorFamilyAndSeparatesVectorBacklog() {
        for (ConnectorFamily family : ConnectorFamily.values()) {
            assertFalse(
                ConnectorCatalog.byFamily(family).isEmpty(),
                "Expected catalog entries for family: " + family);
        }
        assertTrue(ConnectorCatalog.byPhase("VECTOR-BACKLOG").size() >= 4);
        assertEquals(12, ConnectorCatalog.byStatus(SupportStatus.IMPLEMENTED_CORE).size());
        assertTrue(ConnectorCatalog.findById("postgresql").isPresent());
        assertTrue(ConnectorCatalog.findById("qdrant").isPresent());
    }
}
