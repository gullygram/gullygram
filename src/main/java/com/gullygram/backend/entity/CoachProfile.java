package com.gullygram.backend.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Admin-provisioned coach profile — one per COACH user account, holding the
 * sports the coach can teach (each with optional certification documents).
 */
@Entity
@Table(name = "coach_profiles")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = {"user", "taggedSports", "societies", "documents"})
@EqualsAndHashCode(exclude = {"user", "taggedSports", "societies", "documents"})
public class CoachProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "photo_url", length = 500)
    private String photoUrl;

    @Column(name = "experience_years")
    private Integer experienceYears;

    /** Societies this coach is assigned to (admin-managed). */
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
        name = "coach_societies",
        joinColumns = @JoinColumn(name = "coach_profile_id"),
        inverseJoinColumns = @JoinColumn(name = "society_id")
    )
    @Builder.Default
    private java.util.Set<Society> societies = new java.util.HashSet<>();

    /** Society sports this coach is tagged to coach. */
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
        name = "coach_society_sports",
        joinColumns = @JoinColumn(name = "coach_profile_id"),
        inverseJoinColumns = @JoinColumn(name = "society_sport_id")
    )
    @Builder.Default
    private java.util.Set<SocietySport> taggedSports = new java.util.HashSet<>();

    /** Certification/achievement documents (coach level). */
    @OneToMany(mappedBy = "coachProfile", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<CoachDocument> documents = new ArrayList<>();

    @Column(name = "created_by")
    private UUID createdBy;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
