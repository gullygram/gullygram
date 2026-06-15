package com.gullygram.backend.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * A repeating session schedule for a batch (e.g. "MWF 7 AM"). The
 * {@code daysOfWeek} bitmask is Mon..Sun ("1010100" = Mon/Wed/Fri). A nightly
 * generator turns this into concrete {@link Huddle} rows for a rolling window.
 */
@Entity
@Table(name = "huddle_series")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HuddleSeries {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "circle_id", nullable = false)
    @com.fasterxml.jackson.annotation.JsonIgnore
    private Circle circle;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "creator_id", nullable = false)
    @com.fasterxml.jackson.annotation.JsonIgnore
    private User creator;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "host_id")
    @com.fasterxml.jackson.annotation.JsonIgnore
    private User host;

    /** Optional saved route copied onto each generated session. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "route_id")
    @com.fasterxml.jackson.annotation.JsonIgnore
    private Route route;

    /** Optional facility — each generated session reserves the slot on it. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "facility_id")
    @com.fasterxml.jackson.annotation.JsonIgnore
    private Facility facility;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false)
    private Double lat;

    @Column(nullable = false)
    private Double lon;

    @Column(length = 12)
    private String geohash;

    @Column(name = "location_name")
    private String locationName;

    /** Local time of day, "HH:mm". */
    @Column(name = "start_time_local", nullable = false, length = 5)
    private String startTimeLocal;

    @Column(name = "duration_minutes", nullable = false)
    @Builder.Default
    private Integer durationMinutes = 60;

    /** Mon..Sun bitmask, e.g. "1010100" = Mon/Wed/Fri. */
    @Column(name = "days_of_week", nullable = false, length = 7)
    private String daysOfWeek;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Column(name = "max_participants", nullable = false)
    @Builder.Default
    private Integer maxParticipants = 30;

    @Enumerated(EnumType.STRING)
    @Column(name = "gender_filter", nullable = false, length = 20)
    @Builder.Default
    private Huddle.GenderFilter genderFilter = Huddle.GenderFilter.EVERYONE;

    @Column(name = "entry_fee", precision = 10, scale = 2)
    @Builder.Default
    private BigDecimal entryFee = BigDecimal.ZERO;

    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
