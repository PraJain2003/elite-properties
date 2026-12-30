package com.eliteproperties.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** A contact or property enquiry. The admin panel calls these "leads". */
@Getter
@Setter
@Entity
@Table(name = "enquiries", indexes = @Index(name = "idx_enquiry_status", columnList = "status"))
public class Enquiry extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "property_id")
    private Property property;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, length = 254)
    private String email;

    @Column(length = 30)
    private String phone;

    @Column(nullable = false, length = 2000)
    private String message;

    /** new, in_progress or resolved. */
    @Column(nullable = false, length = 12)
    private String status = "new";

    @Column(length = 1000)
    private String adminNote;
}
