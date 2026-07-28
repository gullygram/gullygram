package com.gullygram.backend.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.util.UUID;

/** Snapshot of a member included in an enrollment request (stable over edits). */
@Entity
@Table(name = "enrollment_request_members")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = "request")
@EqualsAndHashCode(exclude = "request")
public class EnrollmentRequestMember {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "request_id", nullable = false)
    private EnrollmentRequest request;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false)
    private Integer age;

    @Column(nullable = false, length = 10)
    private String category;

    /**
     * Which family member this snapshot came from. The snapshot stays the
     * source of truth for what was requested; this is only used at approval
     * time to resolve the person's identity via
     * {@link FamilyMember#getManagedUserId()}. Null for admin-added members.
     */
    @Column(name = "family_member_id")
    private UUID familyMemberId;
}
