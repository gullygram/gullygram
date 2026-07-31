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
 * One promotion. Kept so the parent view can say "Confident since 12 March"
 * rather than showing a bare current value with no story behind it.
 */
@Entity
@Table(name = "society_member_progress_history")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SocietyMemberProgressHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "society_member_id", nullable = false)
    private UUID societyMemberId;

    @Column(nullable = false, length = 60)
    private String stage;

    @Column(length = 300)
    private String note;

    @Column(name = "changed_by")
    private UUID changedBy;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
