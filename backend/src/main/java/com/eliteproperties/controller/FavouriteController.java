package com.eliteproperties.controller;

import com.eliteproperties.security.AuthPrincipal;
import com.eliteproperties.service.FavouriteService;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/favourites")
public class FavouriteController {
    private final FavouriteService favourites;

    public FavouriteController(FavouriteService favourites) {
        this.favourites = favourites;
    }

    @GetMapping
    public Map<String, Object> list(@AuthenticationPrincipal AuthPrincipal user) {
        return Map.of("success", true, "properties", favourites.list(user.userId()));
    }

    @PutMapping("/{propertyId}")
    public Map<String, Object> add(@AuthenticationPrincipal AuthPrincipal user, @PathVariable String propertyId) {
        favourites.add(user.userId(), propertyId);
        return Map.of("success", true);
    }

    @DeleteMapping("/{propertyId}")
    public Map<String, Object> remove(@AuthenticationPrincipal AuthPrincipal user, @PathVariable String propertyId) {
        favourites.remove(user.userId(), propertyId);
        return Map.of("success", true);
    }
}
