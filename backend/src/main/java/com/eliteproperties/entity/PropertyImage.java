package com.eliteproperties.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Either an external {@code url} (seed data) or uploaded bytes stored in {@code data}. */
@Getter
@Setter
@Entity
@Table(name = "property_images")
public class PropertyImage extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "property_id")
    private Property property;

    @Column(length = 1000)
    private String url;

    @OneToOne(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @JoinColumn(name = "blob_id")
    private ImageBlob blob;

    @Column(length = 60)
    private String contentType;

    @Column(nullable = false)
    private int position;
}
