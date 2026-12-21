package com.innodaredevil.dbbridge.api;

import com.innodaredevil.dbbridge.engine.catalog.CatalogEntry;
import com.innodaredevil.dbbridge.engine.catalog.CatalogEntry.SupportStatus;
import com.innodaredevil.dbbridge.engine.catalog.ConnectorCatalog;
import com.innodaredevil.dbbridge.engine.connector.ConnectorFamily;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes the authoritative SQL and NoSQL connector coverage catalog and honest
 * verification statuses from the migration engine.
 */
@RestController
@RequestMapping("/api/v1/catalog")
public class CatalogController {
    @GetMapping
    public List<CatalogEntry> list(
        @RequestParam(required = false) ConnectorFamily family,
        @RequestParam(required = false) SupportStatus status,
        @RequestParam(required = false) String phase
    ) {
        return ConnectorCatalog.all().stream()
            .filter(e -> family == null || e.family() == family)
            .filter(e -> status == null || e.status() == status)
            .filter(e -> phase == null || phase.isBlank() || e.phase().equalsIgnoreCase(phase))
            .toList();
    }

    @GetMapping("/{id}")
    public ResponseEntity<CatalogEntry> getById(@PathVariable String id) {
        return ConnectorCatalog.findById(id)
            .map(ResponseEntity::ok)
            .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
