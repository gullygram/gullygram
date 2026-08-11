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
 * Admin-managed society (admin panel). Independent of the legacy
 * academy/"My Society" umbrella. Soft-deleted via {@code deleted}.
 */
@Entity
@Table(name = "societies")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@lombok.ToString(exclude = "sports")
@lombok.EqualsAndHashCode(exclude = "sports")
public class Society {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /** Sports this society offers (name + logo + class count). */
    @jakarta.persistence.OneToMany(mappedBy = "society", cascade = jakarta.persistence.CascadeType.ALL, orphanRemoval = true, fetch = jakarta.persistence.FetchType.LAZY)
    @Builder.Default
    private java.util.List<SocietySport> sports = new java.util.ArrayList<>();

    @Column(nullable = false, unique = true, length = 120)
    private String name;

    @Column(name = "full_address", nullable = false, columnDefinition = "TEXT")
    private String fullAddress;

    @Column(name = "banner_url", length = 500)
    private String bannerUrl;

    @Column(nullable = false)
    @Builder.Default
    private Boolean deleted = false;

    @Column(name = "created_by")
    private UUID createdBy;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
