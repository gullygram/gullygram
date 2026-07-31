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
 * A roster member's current rung on their sport's ladder. Keyed on the roster
 * row, which is already per-sport, so a child doing two sports has two records.
 *
 * <p>{@link #currentStage} stores the stage <em>name</em>, not an index into the
 * ladder: an index would silently shift every child's level if an admin inserts
 * a rung. A stage later removed from the ladder still reads correctly here.
 */
@Entity
@Table(name = "society_member_progress")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SocietyMemberProgress {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "society_member_id", nullable = false, unique = true)
    private SocietyMember societyMember;

    @Column(name = "current_stage", length = 60)
    private String currentStage;

    @Column(length = 300)
    private String note;

    @Column(name = "updated_by")
    private UUID updatedBy;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
