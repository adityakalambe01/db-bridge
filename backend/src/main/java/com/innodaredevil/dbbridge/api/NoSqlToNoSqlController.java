package com.innodaredevil.dbbridge.api;

import com.innodaredevil.dbbridge.engine.nosql2nosql.DocumentCopyConfig;
import com.innodaredevil.dbbridge.engine.nosql2nosql.DocumentCopyPreview;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes MongoDB document-copy preview options backed directly by the engine model.
 */
@RestController
@RequestMapping("/api/v1/nosql-to-nosql")
public class NoSqlToNoSqlController {
    @PostMapping("/copy-preview")
    public DocumentCopyPreview previewCopy(@RequestBody DocumentCopyConfig config) {
        if (config == null) {
            throw new IllegalArgumentException("DocumentCopyConfig is required");
        }
        return DocumentCopyPreview.build(config);
    }
}
