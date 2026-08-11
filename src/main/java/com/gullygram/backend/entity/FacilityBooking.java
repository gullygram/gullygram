package com.gullygram.backend.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * A reservation of a {@link Facility} for a time window. A coaching booking
 * links the {@code huddleId} of the session; a casual booking does not.
 */
@Entity
@Table(name = "facility_bookings")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FacilityBooking {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "facility_id", nullable = false)
    @com.fasterxml.jackson.annotation.JsonIgnore
    private Facility facility;

    @Column(name = "start_time", nullable = false)
    private LocalDateTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalDateTime endTime;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "booked_by", nullable = false)
    private User bookedBy;

    /** Set when the booking is a coaching session. */
    @Column(name = "huddle_id")
    private UUID huddleId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    @Builder.Default
    private Status status = Status.BOOKED;

    /** BOOKING = a real reservation; BLOCK = admin block for offline/walk-in/maintenance. */
    @Column(nullable = false, length = 16)
    @Builder.Default
    private String kind = "BOOKING";

    @Column(length = 300)
    private String note;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    public enum Status { BOOKED, CANCELLED }
}
