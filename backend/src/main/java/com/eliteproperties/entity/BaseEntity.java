package com.eliteproperties.entity;

import jakarta.persistence.*;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.HexFormat;
import lombok.Getter;
import lombok.Setter;

/**
 * Shared columns. IDs are 24-character hex strings so the existing React website and admin
 * (which validate that format) keep working without changes. {@code version} powers optimistic locking.
 */
@Getter
@Setter
@MappedSuperclass
public abstract class BaseEntity {
    private static final SecureRandom RANDOM = new SecureRandom();

    @Id
    @Column(length = 24, updatable = false)
    private String id;

    @Version
    private long version;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    public static String newId() {
        byte[] bytes = new byte[12];
        RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    @PrePersist
    void onCreate() {
        if (id == null) id = newId();
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }
}
