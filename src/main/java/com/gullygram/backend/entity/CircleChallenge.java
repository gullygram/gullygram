package com.gullygram.backend.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * A challenge a circle/club owner posts to the circle. Members compete on a
 * leaderboard over [startDate, endDate]; standings are computed live from
 * logged runs (v1 metric = DISTANCE). The top 3 are surfaced as winners.
 */
@Entity
@Table(name = "circle_challenges")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CircleChallenge {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "circle_id", nullable = false)
    @com.fasterxml.jackson.annotation.JsonIgnore
    private Circle circle;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private Metric metric = Metric.DISTANCE;

    /** Optional per-member target — drives the personal progress bar. */
    @Column(name = "goal_value", precision = 9, scale = 2)
    private BigDecimal goalValue;

    /** Optional club total — drives the collective progress bar. */
    @Column(name = "collective_goal", precision = 11, scale = 2)
    private BigDecimal collectiveGoal;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Column(length = 280)
    private String reward;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    @Builder.Default
    private Status status = Status.ACTIVE;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by", nullable = false)
    @com.fasterxml.jackson.annotation.JsonIgnore
    private User createdBy;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    /** v1 supports DISTANCE; the rest map to existing leaderboard lanes later. */
    public enum Metric { DISTANCE, ATTENDANCE, STREAK, PACE }

    public enum Status { ACTIVE, CLOSED }
}
