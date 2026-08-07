package com.gullygram.backend.entity;

import jakarta.persistence.*;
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

    public SocietyMember() {}

    public SocietyMember(UUID id, SocietySport societySport, User user, Integer age, Status status, Source source, UUID enrollmentRequestId, UUID addedBy, LocalDateTime joinedAt, LocalDateTime updatedAt) {
        this.id = id;
        this.societySport = societySport;
        this.user = user;
        this.age = age;
        this.status = status;
        this.source = source;
        this.enrollmentRequestId = enrollmentRequestId;
        this.addedBy = addedBy;
        this.joinedAt = joinedAt;
        this.updatedAt = updatedAt;
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public SocietySport getSocietySport() { return societySport; }
    public void setSocietySport(SocietySport societySport) { this.societySport = societySport; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public Integer getAge() { return age; }
    public void setAge(Integer age) { this.age = age; }

    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }

    public Source getSource() { return source; }
    public void setSource(Source source) { this.source = source; }

    public UUID getEnrollmentRequestId() { return enrollmentRequestId; }
    public void setEnrollmentRequestId(UUID enrollmentRequestId) { this.enrollmentRequestId = enrollmentRequestId; }

    public UUID getAddedBy() { return addedBy; }
    public void setAddedBy(UUID addedBy) { this.addedBy = addedBy; }

    public LocalDateTime getJoinedAt() { return joinedAt; }
    public void setJoinedAt(LocalDateTime joinedAt) { this.joinedAt = joinedAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public static SocietyMemberBuilder builder() {
        return new SocietyMemberBuilder();
    }

    public static class SocietyMemberBuilder {
        private UUID id;
        private SocietySport societySport;
        private User user;
        private Integer age;
        private Status status = Status.ENROLLED;
        private Source source;
        private UUID enrollmentRequestId;
        private UUID addedBy;
        private LocalDateTime joinedAt;
        private LocalDateTime updatedAt;

        public SocietyMemberBuilder id(UUID id) { this.id = id; return this; }
        public SocietyMemberBuilder societySport(SocietySport societySport) { this.societySport = societySport; return this; }
        public SocietyMemberBuilder user(User user) { this.user = user; return this; }
        public SocietyMemberBuilder age(Integer age) { this.age = age; return this; }
        public SocietyMemberBuilder status(Status status) { this.status = status; return this; }
        public SocietyMemberBuilder source(Source source) { this.source = source; return this; }
        public SocietyMemberBuilder enrollmentRequestId(UUID enrollmentRequestId) { this.enrollmentRequestId = enrollmentRequestId; return this; }
        public SocietyMemberBuilder addedBy(UUID addedBy) { this.addedBy = addedBy; return this; }
        public SocietyMemberBuilder joinedAt(LocalDateTime joinedAt) { this.joinedAt = joinedAt; return this; }
        public SocietyMemberBuilder updatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; return this; }

        public SocietyMember build() {
            return new SocietyMember(id, societySport, user, age, status, source, enrollmentRequestId, addedBy, joinedAt, updatedAt);
        }
    }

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
