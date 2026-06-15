package com.gullygram.backend.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "huddle")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = {"creator", "participants"})
@EqualsAndHashCode(exclude = {"creator", "participants"})
public class Huddle {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "creator_id", nullable = false)
    @com.fasterxml.jackson.annotation.JsonIgnore
    private User creator;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "circle_id")
    @com.fasterxml.jackson.annotation.JsonIgnore
    private Circle circle;

    /**
     * Operational owner of this single huddle (distinct from creator and from
     * the circle owner). Defaults to NULL — application logic treats the
     * creator as host when no explicit host is set. Drives QR generation
     * rights, recap-approval notification, and per-huddle peer ratings.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "host_id")
    @com.fasterxml.jackson.annotation.JsonIgnore
    private User host;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    // Location
    @Column(nullable = false)
    private Double lat;

    @Column(nullable = false)
    private Double lon;

    @Column(length = 12)
    private String geohash;

    @Column(name = "location_name")
    private String locationName;

    @Column(name = "photo_url")
    private String photoUrl;

    @Column(name = "external_link")
    private String externalLink;

    // Time
    @Column(name = "start_time", nullable = false)
    private LocalDateTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalDateTime endTime;

    // Rules
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private HuddleStatus status = HuddleStatus.OPEN;

    @Column(name = "max_participants", nullable = false)
    @Builder.Default
    private Integer maxParticipants = 5;

    @Enumerated(EnumType.STRING)
    @Column(name = "gender_filter", nullable = false, length = 20)
    @Builder.Default
    private GenderFilter genderFilter = GenderFilter.EVERYONE;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @Column(name = "entry_fee", precision = 10, scale = 2)
    @Builder.Default
    private BigDecimal entryFee = BigDecimal.ZERO;

    /** The recurring series that generated this huddle, if any. */
    @Column(name = "series_id")
    private UUID seriesId;

    /** Optional saved route — its distance is auto-credited to attendees on completion. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "route_id")
    @com.fasterxml.jackson.annotation.JsonIgnore
    private Route route;

    /** Optional facility (court/pool) this session is held at — reserves the slot. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "facility_id")
    @com.fasterxml.jackson.annotation.JsonIgnore
    private Facility facility;

    @Column(name = "qr_token", length = 64)
    private String qrToken;

    @Column(name = "qr_expires_at")
    private LocalDateTime qrExpiresAt;

    /** Stamped by {@code HuddleReminderScheduler} once the T-2h owner push has fired.
     *  Null means "still eligible" (the scheduler's partial index keys off this). */
    @Column(name = "reminder_sent_at")
    private LocalDateTime reminderSentAt;

    @OneToMany(mappedBy = "huddle", cascade = CascadeType.ALL)
    @Builder.Default
    @com.fasterxml.jackson.annotation.JsonIgnore
    private Set<HuddleParticipant> participants = new HashSet<>();

    public enum HuddleStatus {
        OPEN, FULL, CANCELLED, COMPLETED
    }

    public enum GenderFilter {
        EVERYONE, WOMEN_ONLY, MEN_ONLY
    }

    public boolean isDeleted() {
        return deletedAt != null;
    }

    public void softDelete() {
        this.deletedAt = LocalDateTime.now();
        this.status = HuddleStatus.CANCELLED;
    }
}
