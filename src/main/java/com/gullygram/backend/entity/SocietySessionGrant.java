package com.gullygram.backend.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Sessions granted to a roster member — a prepaid class pack. The member's
 * balance is {@code SUM(sessions) - live consuming attendance}, derived rather
 * than cached, so it is always explainable and an undone attendance returns its
 * credit by construction.
 *
 * <p>{@code sessions} may be negative: a mis-typed grant is corrected with a
 * compensating row rather than an edit, leaving the trail intact.
 */
@Entity
@Table(name = "society_session_grants")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SocietySessionGrant {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "society_member_id", nullable = false)
    private SocietyMember societyMember;

    @Column(nullable = false)
    private Integer sessions;

    @Column(length = 200)
    private String note;

    @Column(name = "granted_by")
    private UUID grantedBy;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
