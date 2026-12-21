package com.innodaredevil.dbbridge.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.innodaredevil.dbbridge.engine.catalog.CatalogEntry.SupportStatus;
import com.innodaredevil.dbbridge.engine.connector.ConnectorFamily;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class CatalogControllerTest {
    private final CatalogController controller = new CatalogController();

    @Test
    void filtersByFamilyStatusAndPhase() {
        var all = controller.list(null, null, null);
        assertTrue(all.size() >= 80);

        var vectors = controller.list(ConnectorFamily.VECTOR, null, "VECTOR-BACKLOG");
        assertFalse(vectors.isEmpty());
        assertTrue(vectors.stream().allMatch(e -> e.family() == ConnectorFamily.VECTOR));

        var core = controller.list(null, SupportStatus.IMPLEMENTED_CORE, null);
        assertEquals(11, core.size());
    }

    @Test
    void returnsEntryOrNotFound() {
        assertEquals(HttpStatus.OK, controller.getById("mongodb").getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, controller.getById("nonexistent-db").getStatusCode());
    }
}
