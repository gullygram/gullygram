package com.gullygram.backend.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * One skill bar within a {@link StudentSkillProfile} — e.g. "Freestyle"
 * at level 4, 80% toward the next level.
 */
@Entity
@Table(name = "student_skills", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"profile_id", "skill_name"})
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = "profile")
@EqualsAndHashCode(exclude = "profile")
public class StudentSkill {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "profile_id", nullable = false)
    @com.fasterxml.jackson.annotation.JsonIgnore
    private StudentSkillProfile profile;

    @Column(name = "skill_name", nullable = false, length = 60)
    private String skillName;

    @Column(nullable = false)
    @Builder.Default
    private Integer level = 0;

    @Column(name = "progress_pct", nullable = false)
    @Builder.Default
    private Integer progressPct = 0;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
