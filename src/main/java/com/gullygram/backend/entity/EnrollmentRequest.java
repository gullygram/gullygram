package com.gullygram.backend.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** A demo or enroll request for a sport within a society. */
@Entity
@Table(name = "enrollment_requests")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = "members")
@EqualsAndHashCode(exclude = "members")
public class EnrollmentRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "society_id", nullable = false)
    private UUID societyId;

    @Column(name = "sport_name", nullable = false, length = 60)
    private String sportName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Type type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    @Builder.Default
    private Status status = Status.PENDING;

    @OneToMany(mappedBy = "request", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<EnrollmentRequestMember> members = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "decided_at")
    private LocalDateTime decidedAt;

    @Column(name = "decided_by")
    private UUID decidedBy;

    /** Reject reason, shown to the requester. Required on reject, null on approve. */
    @Column(name = "decision_note", length = 300)
    private String decisionNote;

    public enum Type {
        DEMO, ENROLL
    }

    public enum Status {
        PENDING, ACCEPTED, REJECTED, CANCELLED
    }
}
