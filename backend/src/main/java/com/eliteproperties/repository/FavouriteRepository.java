package com.eliteproperties.repository;

import com.eliteproperties.entity.Favourite;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FavouriteRepository extends JpaRepository<Favourite, String> {
    List<Favourite> findByUserIdOrderByCreatedAtDesc(String userId);
    Optional<Favourite> findByUserIdAndPropertyId(String userId, String propertyId);
}
