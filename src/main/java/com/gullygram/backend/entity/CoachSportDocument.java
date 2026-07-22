package com.gullygram.backend.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.util.UUID;

/** Certification/achievement document attached to a coach's sport (URL in storage). */
@Entity
@Table(name = "coach_sport_documents")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = "coachSport")
@EqualsAndHashCode(exclude = "coachSport")
public class CoachSportDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "coach_sport_id", nullable = false)
    private CoachSport coachSport;

    @Column(name = "document_name", length = 120)
    private String documentName;

    @Column(name = "document_url", nullable = false, length = 500)
    private String documentUrl;
}
