package com.gullygram.backend.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.util.UUID;

/**
 * One rung of a sport's progression ladder, e.g. Beginner → Improver →
 * Confident. Ordered by {@link #position}; a sport with no stages has no ladder
 * and attendance still works, so progression is never a prerequisite.
 */
@Entity
@Table(name = "society_sport_stages", uniqueConstraints = {
    @UniqueConstraint(name = "uq_society_sport_stages_name",
        columnNames = {"society_sport_id", "name"})
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = "societySport")
@EqualsAndHashCode(exclude = "societySport")
public class SocietySportStage {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "society_sport_id", nullable = false)
    @com.fasterxml.jackson.annotation.JsonIgnore
    private SocietySport societySport;

    @Column(nullable = false)
    private Integer position;

    @Column(nullable = false, length = 60)
    private String name;
}
