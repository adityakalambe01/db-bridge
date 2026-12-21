package com.innodaredevil.dbbridge.api;

import java.time.Instant;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class SystemStatusController {
    private final boolean testMode;

    public SystemStatusController(
        @Value("${dbbridge.test-mode:true}") boolean testMode
    ) {
        this.testMode = testMode;
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        return Map.of(
            "name", "InnoDareDevil DB Bridge",
            "status", "operational",
            "testMode", testMode,
            "startedAt", Instant.now()
        );
    }
}
