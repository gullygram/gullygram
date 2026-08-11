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

    /** Global authorization role — orthogonal to accountType and AcademyStaff.StaffRole. */
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    @Builder.Default
    private Role role = Role.USER;

    /** Set on a managed child (no credentials) → points to the parent who manages them. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "managed_by_user_id")
    @com.fasterxml.jackson.annotation.JsonIgnore
    private User managedBy;

    /** True once a parent has linked this kid (has a guardian). */
    public boolean isManaged() {
        return managedBy != null;
    }

    /** True for a credential-less managed kid profile, whether or not a parent has linked yet. */
    public boolean isManagedKid() {
        return email == null && phone == null && passwordHash == null;
    }

    @Column(name = "marketing_category", length = 50)
    private String marketingCategory;

    @Column(name = "last_marketing_post_at")
    private LocalDateTime lastMarketingPostAt;

    @Column(name = "karma_score")
    @Builder.Default
    private Integer karmaScore = 100;

    @Column(name = "email_verified", nullable = false)
    @Builder.Default
    private Boolean emailVerified = false;

    @Column(name = "email_verification_token")
    private String emailVerificationToken;

    @Column(name = "email_verification_expires_at")
    private LocalDateTime emailVerificationExpiresAt;

    @Column(name = "password_reset_token")
    private String passwordResetToken;

    @Column(name = "password_reset_expires_at")
    private LocalDateTime passwordResetExpiresAt;

    @Column(name = "streak_count", nullable = false)
    @Builder.Default
    private Integer streakCount = 0;

    @Column(name = "streak_last_action_date")
    private LocalDate streakLastActionDate;

    @Column(name = "streak_grace_used_at")
    private LocalDate streakGraceUsedAt;

    public enum UserStatus {
        ACTIVE, SUSPENDED, DELETED
    }

    public enum AccountType {
        INDIVIDUAL, COMPANY
    }

    public enum Role {
        USER, COACH, ADMIN
    }
}
