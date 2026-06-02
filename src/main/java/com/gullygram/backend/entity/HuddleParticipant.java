package com.gullygram.backend.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "huddle_participant", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"huddle_id", "user_id"})
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HuddleParticipant {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "huddle_id", nullable = false)
    private Huddle huddle;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private ParticipantStatus status = ParticipantStatus.JOINED;

    @CreationTimestamp
    @Column(name = "joined_at", nullable = false, updatable = false)
    private LocalDateTime joinedAt;

    @Column(name = "checked_in", nullable = false)
    @Builder.Default
    private Boolean checkedIn = false;

    @Column(name = "checked_in_at")
    private LocalDateTime checkedInAt;

    // --- Post-run submission (Strava-hybrid v0) -----------------------------
    // Populated when a runner submits their distance/time after a huddle,
    // either by pasting a Strava activity URL or typing the numbers
    // manually. Drives the per-circle leaderboard's distance and pace lanes.

    @Column(name = "run_distance_km", precision = 6, scale = 2)
    private BigDecimal runDistanceKm;

    @Column(name = "run_duration_seconds")
    private Integer runDurationSeconds;

    /** Pace stored explicitly so the leaderboard MIN(pace) query is index-cheap. */
    @Column(name = "run_pace_seconds_per_km")
    private Integer runPaceSecondsPerKm;

    @Enumerated(EnumType.STRING)
    @Column(name = "run_source", length = 20)
    private RunSource runSource;

    @Column(name = "run_strava_url", length = 500)
    private String runStravaUrl;

    /** Parsed out of the Strava URL at submission; lets v1 webhook import de-dupe. */
    @Column(name = "run_strava_activity_id")
    private Long runStravaActivityId;

    @Column(name = "run_submitted_at")
    private LocalDateTime runSubmittedAt;

    /** True once a session's route distance has been auto-credited to this attendee. */
    @Column(name = "route_credited", nullable = false)
    @Builder.Default
    private Boolean routeCredited = false;

    public enum ParticipantStatus {
        JOINED, LEFT, REMOVED
    }

    /**
     * How the run was reported.
     * <ul>
     *   <li>{@code STRAVA_LINK} — runner pasted a Strava activity URL. For v0
     *       we trust the typed distance/time alongside; v1 swaps in OAuth-
     *       authenticated auto-import from Strava.</li>
     *   <li>{@code MANUAL} — runner typed the numbers, no Strava reference.</li>
     * </ul>
     */
    public enum RunSource {
        STRAVA_LINK, MANUAL, ROUTE_VERIFIED
    }
}
