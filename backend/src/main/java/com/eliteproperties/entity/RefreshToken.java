package com.eliteproperties.entity;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

/** Server-side record of an issued refresh token (only a SHA-256 hash is stored). */
@Getter
@Setter
@Entity
@Table(name = "refresh_tokens", indexes = @Index(name = "idx_refresh_hash", columnList = "tokenHash", unique = true))
public class RefreshToken extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(nullable = false, length = 64)
    private String tokenHash;

    /** user or admin: the two sign-in areas keep separate sessions. */
    @Column(nullable = false, length = 6)
    private String scope;

    @Column(nullable = false)
    private Instant expiresAt;

    private boolean revoked;
}
