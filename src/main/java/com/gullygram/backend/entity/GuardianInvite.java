package com.gullygram.backend.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * A coach-created code that lets a parent link to (and then track) a managed
 * child. The coach shares {@code code}; the parent enters it to claim the kid.
 */
@Entity
@Table(name = "guardian_invites")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GuardianInvite {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "child_user_id", nullable = false)
    private User childUser;

    @Column(nullable = false, unique = true, length = 12)
    private String code;

    /** Optional parent phone/email the coach noted. */
    @Column(length = 120)
    private String contact;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by", nullable = false)
    @com.fasterxml.jackson.annotation.JsonIgnore
    private User createdBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    @Builder.Default
    private Status status = Status.PENDING;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    public enum Status { PENDING, LINKED }
}
