package com.gullygram.backend.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * A bookable, exclusive resource (Court 1 / Pool / Turf) on a society/venue
 * circle. Bookings against it are conflict-checked so a coaching class and
 * casual players never collide.
 */
@Entity
@Table(name = "facilities")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Facility {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "circle_id", nullable = false)
    @com.fasterxml.jackson.annotation.JsonIgnore
    private Circle circle;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(length = 40)
    private String type;

    /** Operating hours, "HH:mm". */
    @Column(name = "open_time", nullable = false, length = 5)
    @Builder.Default
    private String openTime = "06:00";

    @Column(name = "close_time", nullable = false, length = 5)
    @Builder.Default
    private String closeTime = "22:00";

    @Column(name = "slot_minutes", nullable = false)
    @Builder.Default
    private Integer slotMinutes = 60;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by", nullable = false)
    @com.fasterxml.jackson.annotation.JsonIgnore
    private User createdBy;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
