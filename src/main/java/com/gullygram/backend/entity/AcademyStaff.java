package com.gullygram.backend.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * A person on an academy's roster. OWNER/MANAGER see everything across all
 * coaches and batches; a COACH sees only the batches they are assigned to.
 */
@Entity
@Table(name = "academy_staff", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"academy_id", "user_id"})
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AcademyStaff {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "academy_id", nullable = false)
    @com.fasterxml.jackson.annotation.JsonIgnore
    private Academy academy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private StaffRole role = StaffRole.COACH;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    public enum StaffRole {
        OWNER, MANAGER, COACH
    }
}
