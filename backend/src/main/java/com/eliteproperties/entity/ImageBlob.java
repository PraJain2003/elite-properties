package com.eliteproperties.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Raw photo bytes, kept apart so listing queries never load them. */
@Getter
@Setter
@Entity
@Table(name = "property_image_data")
public class ImageBlob {
    @Id
    @Column(length = 24, updatable = false)
    private String id = BaseEntity.newId();

    @Lob
    @Column(columnDefinition = "LONGBLOB", nullable = false)
    private byte[] data;
}
