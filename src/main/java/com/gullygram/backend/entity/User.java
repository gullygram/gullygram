package com.gullygram.backend.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "users")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = "profile")
@EqualsAndHashCode(exclude = "profile")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(unique = true)
    private String email;

    @Column(unique = true, length = 20)
    private String phone;

    @Column(name = "password_hash")
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(length = 50)
    @Builder.Default
    private UserStatus status = UserStatus.ACTIVE;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @OneToOne(mappedBy = "user", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private UserProfile profile;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", length = 20)
    @Builder.Default
    private AccountType accountType = AccountType.INDIVIDUAL;

    @Column(name = "marketing_category", length = 50)
    private String marketingCategory;

    @Column(name = "last_marketing_post_at")
    private LocalDateTime lastMarketingPostAt;

    @Column(name = "karma_score")
    @Builder.Default
    private Integer karmaScore = 100;

    /**
     * Current daily-streak length. Ticks on any streak-qualifying action
     * (RSVP, check-in, daily prompt, photo). Reset by StreakResetScheduler
     * when a user misses two consecutive days without an available weekly
     * grace day.
     */
    @Column(name = "streak_count", nullable = false)
    @Builder.Default
    private Integer streakCount = 0;

    /** Date of the most recent streak-qualifying action. */
    @Column(name = "streak_last_action_date")
    private LocalDate streakLastActionDate;

    /**
     * Date of the most recent missed day this user's streak was forgiven
     * for. One grace day per ISO week is allowed; see {@code StreakService}
     * for the comparison logic.
     */
    @Column(name = "streak_grace_used_at")
    private LocalDate streakGraceUsedAt;

    public enum UserStatus {
        ACTIVE, SUSPENDED, DELETED
    }

    public enum AccountType {
        INDIVIDUAL, COMPANY
    }
}
