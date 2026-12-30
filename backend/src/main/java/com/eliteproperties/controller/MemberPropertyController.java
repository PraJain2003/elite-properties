package com.eliteproperties.controller;

import com.eliteproperties.security.AuthPrincipal;
import com.eliteproperties.service.PropertyService;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartRequest;

/** A signed-in member's own listings. New and edited listings wait for admin approval. */
@RestController
@RequestMapping("/api/user/properties")
public class MemberPropertyController {
    private final PropertyService properties;

    public MemberPropertyController(PropertyService properties) {
        this.properties = properties;
    }

    @PostMapping(consumes = "multipart/form-data")
    public Map<String, Object> create(@AuthenticationPrincipal AuthPrincipal user, @RequestParam Map<String, String> fields,
                                      MultipartRequest request) {
        var dto = properties.create(fields, ProductController.files(request), user.userId(), false);
        return Map.of("success", true, "message", "Listing submitted for review", "property", dto);
    }

    @GetMapping
    public Map<String, Object> mine(@AuthenticationPrincipal AuthPrincipal user, @RequestParam(defaultValue = "1") int page,
                                    @RequestParam(defaultValue = "12") int limit) {
        return properties.listOwned(user.userId(), page, limit);
    }

    @GetMapping("/{id}")
    public Map<String, Object> one(@AuthenticationPrincipal AuthPrincipal user, @PathVariable String id) {
        return Map.of("success", true, "property", properties.getOwned(id, user.userId()));
    }

    @PutMapping(value = "/{id}", consumes = "multipart/form-data")
    public Map<String, Object> update(@AuthenticationPrincipal AuthPrincipal user, @PathVariable String id,
                                      @RequestParam Map<String, String> fields, MultipartRequest request) {
        var dto = properties.update(id, fields, ProductController.files(request), user.userId(), false);
        return Map.of("success", true, "message", "Listing updated and sent for review", "property", dto);
    }

    @DeleteMapping("/{id}")
    public Map<String, Object> delete(@AuthenticationPrincipal AuthPrincipal user, @PathVariable String id,
                                      @RequestBody(required = false) Map<String, Object> body) {
        Object v = body == null ? null : body.get("expectedVersion");
        properties.archiveOwned(id, user.userId(), v == null ? null : v.toString());
        return Map.of("success", true, "message", "Listing removed");
    }
}
