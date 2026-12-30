package com.eliteproperties.controller;

import com.eliteproperties.entity.PropertyImage;
import com.eliteproperties.service.PropertyService;
import java.time.Duration;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** Serves photos that were uploaded through the admin panel or the member listing form. */
@RestController
@RequestMapping("/api/images")
public class ImageController {
    private final PropertyService properties;

    public ImageController(PropertyService properties) {
        this.properties = properties;
    }

    @GetMapping("/{id}")
    public ResponseEntity<byte[]> image(@PathVariable String id) {
        PropertyImage img = properties.image(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(img.getContentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic().immutable())
                .header("X-Content-Type-Options", "nosniff")
                .header("Cross-Origin-Resource-Policy", "cross-origin")
                .body(img.getBlob().getData());
    }
}
