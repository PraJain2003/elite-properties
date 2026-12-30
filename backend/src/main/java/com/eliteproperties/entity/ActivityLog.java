package com.eliteproperties.entity;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

/** Append-only audit trail. Rows are never updated. */
@Getter
@Setter
@Entity
@Table(name = "activity_logs", indexes = {
        @Index(name = "idx_log_created", columnList = "createdAt"),
        @Index(name = "idx_log_action", columnList = "action"),
        @Index(name = "idx_log_target", columnList = "targetType,targetId")})
public class ActivityLog {
    @Id
    @Column(length = 24, updatable = false)
    private String id = BaseEntity.newId();

    /** admin, user or system. */
    @Column(nullable = false, length = 10)
    private String actorType;

    @Column(length = 24)
    private String actorId;

    @Column(length = 254)
    private String actorEmail;

    @Column(nullable = false, length = 60)
    private String action;

    @Column(length = 20)
    private String targetType;

    @Column(length = 24)
    private String targetId;

    @Column(length = 1000)
    private String details;

    @Column(length = 64)
    private String ipAddress;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();
}
