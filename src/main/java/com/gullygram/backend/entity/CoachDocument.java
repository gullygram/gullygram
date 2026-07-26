package com.gullygram.backend.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.util.UUID;

/** A coach's certification/achievement document (coach level). */
@Entity
@Table(name = "coach_documents")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = "coachProfile")
@EqualsAndHashCode(exclude = "coachProfile")
public class CoachDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "coach_profile_id", nullable = false)
    private CoachProfile coachProfile;

    @Column(length = 120)
    private String name;

    @Column(nullable = false, length = 500)
    private String url;
}
