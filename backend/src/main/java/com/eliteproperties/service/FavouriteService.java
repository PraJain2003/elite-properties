package com.eliteproperties.service;

import com.eliteproperties.dto.PropertyDto;
import com.eliteproperties.entity.Favourite;
import com.eliteproperties.exception.ApiException;
import com.eliteproperties.repository.FavouriteRepository;
import com.eliteproperties.repository.PropertyRepository;
import com.eliteproperties.repository.UserRepository;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FavouriteService {
    private final FavouriteRepository favourites;
    private final PropertyRepository properties;
    private final UserRepository users;
    private final String publicUrl;

    public FavouriteService(FavouriteRepository favourites, PropertyRepository properties, UserRepository users,
                            @Value("${app.public-url}") String publicUrl) {
        this.favourites = favourites;
        this.properties = properties;
        this.users = users;
        this.publicUrl = publicUrl.replaceAll("/+$", "");
    }

    @Transactional(readOnly = true)
    public List<PropertyDto> list(String userId) {
        return favourites.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(f -> f.getProperty())
                .filter(p -> "active".equals(p.getStatus()))
                .map(p -> PropertyDto.of(p, publicUrl, false)).toList();
    }

    @Transactional
    public void add(String userId, String propertyId) {
        if (favourites.findByUserIdAndPropertyId(userId, propertyId).isPresent()) return;
        Favourite f = new Favourite();
        f.setUser(users.getReferenceById(userId));
        f.setProperty(properties.findById(propertyId).orElseThrow(() -> ApiException.notFound("Property not found")));
        favourites.save(f);
    }

    @Transactional
    public void remove(String userId, String propertyId) {
        favourites.findByUserIdAndPropertyId(userId, propertyId).ifPresent(favourites::delete);
    }
}
