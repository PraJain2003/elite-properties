package com.eliteproperties.entity;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "users", indexes = @Index(name = "idx_users_status", columnList = "status"))
public class User extends BaseEntity {
    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, unique = true, length = 254)
    private String email;

    @Column(nullable = false, length = 100)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Role role = Role.USER;

    /** active, suspended, banned or deleted. */
    @Column(nullable = false, length = 12)
    private String status = "active";

    private Instant suspendedUntil;

    @Column(nullable = false)
    private boolean emailVerified = true;
}
