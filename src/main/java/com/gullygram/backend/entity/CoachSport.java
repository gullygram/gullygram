package com.gullygram.backend.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** One sport a coach can teach, with optional certification documents. */
@Entity
@Table(name = "coach_sports")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = {"coachProfile", "documents"})
@EqualsAndHashCode(exclude = {"coachProfile", "documents"})
public class CoachSport {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "coach_profile_id", nullable = false)
    private CoachProfile coachProfile;

    @Column(name = "sport_name", nullable = false, length = 60)
    private String sportName;

    @Column(name = "class_count", nullable = false)
    @Builder.Default
    private Integer classCount = 0;

    @OneToMany(mappedBy = "coachSport", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<CoachSportDocument> documents = new ArrayList<>();
}
