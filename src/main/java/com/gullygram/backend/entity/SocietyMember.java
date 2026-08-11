package com.gullygram.backend.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * A person on a society's roster for one sport. Reached either by an admin
 * approving an enrollment request or by an admin adding someone directly —
 * both paths write this same row.
 *
 * <p>{@code user} may be a credential-less account (see
 * {@link User#isManagedKid()}) for someone who never signed up, which is what
 * lets attendance and skill tracking attach to them later.
 */
@Entity
@Table(name = "society_members", uniqueConstraints = {
    @UniqueConstraint(name = "uq_society_members_sport_user",
        columnNames = {"society_sport_id", "user_id"})
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SocietyMember {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "society_sport_id", nullable = false)
    private SocietySport societySport;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    /**
     * Age as entered when they joined. Snapshotted rather than derived from
     * {@code UserProfile.dob} because family members are captured as an age,
     * matching the existing "age stored as entered" decision. The INFANT /
     * CHILD / ADULT band is computed live from this via the age-bands config.
     */
    @Column(nullable = false)
    private Integer age;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    @Builder.Default
    private Status status = Status.ENROLLED;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Source source;

    /** The request that produced this row, when {@code source = REQUEST}. */
    @Column(name = "enrollment_request_id")
    private UUID enrollmentRequestId;

    /** The admin who approved or added. */
    @Column(name = "added_by")
    private UUID addedBy;

    @CreationTimestamp
    @Column(name = "joined_at", updatable = false)
    private LocalDateTime joinedAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public enum Status {
        /** Approved for a demo — on the roster so trial turnout is trackable. */
        TRIAL,
        ENROLLED,
        /** Left, or added by mistake. Never hard-deleted, so history survives. */
        INACTIVE
    }

    public enum Source {
        REQUEST, ADMIN
    }
}
