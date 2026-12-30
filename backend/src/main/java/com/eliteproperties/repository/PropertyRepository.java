package com.eliteproperties.repository;

import com.eliteproperties.entity.Property;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface PropertyRepository extends JpaRepository<Property, String>, JpaSpecificationExecutor<Property> {
    long countByStatus(String status);
    long countByOwnerId(String ownerId);

    @Query("select coalesce(avg(p.price),0) from Property p where p.status = 'active'")
    double averagePrice();

    @EntityGraph(attributePaths = {"owner"})
    Optional<Property> findWithOwnerById(String id);
}
