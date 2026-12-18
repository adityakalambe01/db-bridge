package com.innodaredevil.dbbridge.connection;

import java.security.Principal;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/connections")
public class ConnectionController {
    private final ConnectionService service;

    public ConnectionController(ConnectionService service) {
        this.service = service;
    }

    @GetMapping
    public List<ConnectionDtos.Response> list(Principal principal) {
        return service.list(principal);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ConnectionDtos.Response create(
        Principal principal,
        @RequestBody ConnectionDtos.WriteRequest request
    ) {
        return service.create(principal, request);
    }

    @GetMapping("/{id}")
    public ConnectionDtos.Response get(
        Principal principal,
        @PathVariable("id") UUID id
    ) {
        return service.get(principal, id);
    }

    @PutMapping("/{id}")
    public ConnectionDtos.Response update(
        Principal principal,
        @PathVariable("id") UUID id,
        @RequestBody ConnectionDtos.WriteRequest request
    ) {
        return service.update(principal, id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(Principal principal, @PathVariable("id") UUID id) {
        if (!service.delete(principal, id)) {
            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Connection profile not found");
        }
    }

    @PostMapping("/{id}/test")
    public ConnectionDtos.TestResponse test(
        Principal principal,
        @PathVariable("id") UUID id
    ) {
        return service.test(principal, id);
    }

    @PostMapping("/{id}/discover")
    public ConnectionDtos.DiscoveryResponse discover(
        Principal principal,
        @PathVariable("id") UUID id,
        @RequestParam(value = "limit", defaultValue = "100") int limit
    ) {
        return service.discover(principal, id, limit);
    }

    @GetMapping("/{id}/snapshots")
    public List<ConnectionDtos.SnapshotResponse> snapshots(
        Principal principal,
        @PathVariable("id") UUID id
    ) {
        return service.snapshots(principal, id);
    }

    @PostMapping("/selection/test")
    public ConnectionDtos.SourceTargetTestResponse testSelection(
        Principal principal,
        @RequestBody ConnectionDtos.SourceTargetRequest request
    ) {
        return service.testSelection(principal, request);
    }
}
