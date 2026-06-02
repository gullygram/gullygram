package com.gullygram.backend.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * A self-logged run toward a {@link CircleChallenge} — no session/QR required.
 * The service computes pace and sets {@code flagged} when the pace is
 * implausibly fast; flagged runs still count but are surfaced for review.
 */
@Entity
@Table(name = "challenge_run_logs")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChallengeRunLog {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "challenge_id", nullable = false)
    @com.fasterxml.jackson.annotation.JsonIgnore
    private CircleChallenge challenge;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "distance_km", nullable = false, precision = 6, scale = 2)
    private BigDecimal distanceKm;

    @Column(name = "duration_seconds")
    private Integer durationSeconds;

    @Column(name = "pace_seconds_per_km")
    private Integer paceSecondsPerKm;

    @Column(length = 20)
    @Builder.Default
    private String source = "MANUAL";

    @Column(nullable = false)
    @Builder.Default
    private boolean flagged = false;

    @Column(name = "flag_reason", length = 120)
    private String flagReason;

    @CreationTimestamp
    @Column(name = "logged_at", updatable = false)
    private LocalDateTime loggedAt;
}
