package com.eliteproperties.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "appointments", indexes = {
        @Index(name = "idx_appt_status", columnList = "status"),
        @Index(name = "idx_appt_starts", columnList = "startsAt")})
public class Appointment extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "property_id")
    private Property property;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(nullable = false, length = 120)
    private String guestName;

    @Column(nullable = false, length = 254)
    private String guestEmail;

    @Column(nullable = false, length = 30)
    private String guestPhone;

    @Column(nullable = false)
    private LocalDate date;

    @Column(nullable = false, length = 5)
    private String time;

    @Column(nullable = false)
    private Instant startsAt;

    @Column(nullable = false)
    private Instant endsAt;

    /** pending, confirmed, cancelled or completed. */
    @Column(nullable = false, length = 10)
    private String status = "pending";

    @Column(length = 500)
    private String meetingLink;

    @Column(length = 2000)
    private String notes;

    @Column(length = 500)
    private String cancelReason;

    private Integer feedbackRating;

    @Column(length = 1000)
    private String feedbackComment;
}
