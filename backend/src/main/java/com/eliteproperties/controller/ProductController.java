package com.eliteproperties.controller;

import com.eliteproperties.dto.PropertyDto;
import com.eliteproperties.exception.ApiException;
import com.eliteproperties.security.AuthPrincipal;
import com.eliteproperties.service.PropertyService;
import com.eliteproperties.service.PropertyService.Query;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartRequest;

/** Public property catalog plus admin create / update / archive. */
@RestController
@RequestMapping("/api/products")
public class ProductController {
    private final PropertyService properties;

    public ProductController(PropertyService properties) {
        this.properties = properties;
    }

    static Query query(Map<String, String> p, boolean allowStatus) {
        return new Query(p.get("search"), p.get("location"), p.get("type"), p.get("availability"),
                num(p, "minPrice"), num(p, "maxPrice"),
                num(p, "bedrooms") == null ? null : num(p, "bedrooms").intValue(),
                num(p, "bathrooms") == null ? null : num(p, "bathrooms").intValue(),
                p.get("amenities"), allowStatus ? p.get("status") : null, p.get("sort"), null,
                p.containsKey("page") ? intOf(p.get("page"), "page") : 1,
                p.containsKey("limit") ? intOf(p.get("limit"), "limit") : 12);
    }

    private static Long num(Map<String, String> p, String key) {
        String v = p.get(key);
        if (v == null || v.isBlank()) return null;
        try {
            return (long) Double.parseDouble(v);
        } catch (NumberFormatException e) {
            throw ApiException.badRequest("Invalid " + key, key);
        }
    }

    private static int intOf(String v, String key) {
        try {
            return Integer.parseInt(v.trim());
        } catch (NumberFormatException e) {
            throw ApiException.badRequest("Invalid " + key, key);
        }
    }

    @GetMapping("/list")
    public Map<String, Object> list(@RequestParam Map<String, String> params) {
        return properties.listPublic(query(params, false));
    }

    @GetMapping("/single/{id}")
    public Map<String, Object> single(@PathVariable String id) {
        return Map.of("success", true, "property", properties.getPublic(id));
    }

    @PostMapping(value = "/add", consumes = "multipart/form-data")
    public Map<String, Object> add(@AuthenticationPrincipal AuthPrincipal admin, @RequestParam Map<String, String> fields,
                                   MultipartRequest request) {
        PropertyDto dto = properties.create(fields, files(request), admin.userId(), true);
        return Map.of("success", true, "message", "Property added successfully", "property", dto);
    }

    @PostMapping(value = "/update", consumes = "multipart/form-data")
    public Map<String, Object> update(@AuthenticationPrincipal AuthPrincipal admin, @RequestParam Map<String, String> fields,
                                      MultipartRequest request) {
        String id = fields.get("id");
        if (id == null || id.isBlank()) throw ApiException.badRequest("Property ID is required", "id");
        PropertyDto dto = properties.update(id, fields, files(request), admin.userId(), true);
        return Map.of("success", true, "message", "Property updated successfully", "property", dto);
    }

    @PostMapping("/remove")
    public Map<String, Object> remove(@RequestBody Map<String, Object> body) {
        Object id = body.get("id");
        if (id == null) throw ApiException.badRequest("Property ID is required", "id");
        Object v = body.get("expectedVersion");
        PropertyDto dto = properties.archive(id.toString(), v == null ? null : v.toString());
        return Map.of("success", true, "message", "Property archived; linked bookings retained", "property", dto);
    }

    static List<MultipartFile> files(MultipartRequest request) {
        List<MultipartFile> all = new ArrayList<>();
        request.getMultiFileMap().values().forEach(all::addAll);
        return all;
    }
}
