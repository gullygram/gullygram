package com.gullygram.backend.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "circle_members", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"circle_id", "user_id"})
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CircleMember {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "circle_id", nullable = false)
    private Circle circle;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private CircleRole role = CircleRole.MEMBER;

    @Enumerated(EnumType.STRING)
    @Column(name = "subscription_status", nullable = false, length = 20)
    @Builder.Default
    private SubscriptionStatus subscriptionStatus = SubscriptionStatus.FREE;

    /** Trial sessions attended so far — only meaningful while status = TRIAL. */
    @Column(name = "trial_sessions_used", nullable = false)
    @Builder.Default
    private Integer trialSessionsUsed = 0;

    /** When the current paid month lapses. Null for FREE / TRIAL members. */
    @Column(name = "subscription_expires_at")
    private LocalDateTime subscriptionExpiresAt;

    @CreationTimestamp
    @Column(name = "joined_at", updatable = false)
    private LocalDateTime joinedAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public enum CircleRole {
        OWNER, ADMIN, MEMBER
    }

    public enum SubscriptionStatus {
        FREE,           // member of a free circle — permanent
        TRIAL,          // paid circle, in the free trial window
        TRIAL_EXPIRED,  // trial sessions used up, not yet paid
        ACTIVE,         // paid and within the 30-day window
        EXPIRED         // paid window lapsed without renewal
    }
}
