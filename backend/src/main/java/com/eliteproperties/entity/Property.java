package com.eliteproperties.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "properties", indexes = {
        @Index(name = "idx_prop_status", columnList = "status"),
        @Index(name = "idx_prop_purpose", columnList = "purpose"),
        @Index(name = "idx_prop_price", columnList = "price"),
        @Index(name = "idx_prop_location", columnList = "location")})
public class Property extends BaseEntity {
    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, length = 300)
    private String location;

    @Column(nullable = false)
    private long price;

    @Column(nullable = false)
    private int beds;

    @Column(nullable = false)
    private int baths;

    @Column(nullable = false)
    private int sqft;

    @Column(nullable = false, length = 30)
    private String type;

    /** sale or rent. */
    @Column(nullable = false, length = 8)
    private String purpose;

    /** available, sold or rented. */
    @Column(nullable = false, length = 10)
    private String marketStatus = "available";

    @Column(length = 4000)
    private String description = "";

    @Column(length = 30)
    private String phone = "";

    @Column(length = 500)
    private String googleMapLink = "";

    /** pending, active, rejected, expired or archived. */
    @Column(nullable = false, length = 10)
    private String status = "active";

    @Column(length = 500)
    private String rejectionReason;

    private Instant expiresAt;
    private Instant archivedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id")
    private User owner;

    @ElementCollection
    @CollectionTable(name = "property_amenities", joinColumns = @JoinColumn(name = "property_id"))
    @Column(name = "amenity", length = 100)
    private Set<String> amenities = new LinkedHashSet<>();

    @OneToMany(mappedBy = "property", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<PropertyImage> images = new ArrayList<>();
}
