package com.gullygram.backend.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * A student's enrolment into a specific batch ({@link SocietyClass}). This is the
 * batch's own roster (the diagram's "list of studentId" per batch) — distinct
 * from {@link SocietyMember}, which enrols a person into a sport. A member may
 * belong to more than one batch within the same sport.
 */
@Entity
@Table(name = "society_class_member", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"class_id", "society_member_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SocietyClassMember {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "class_id", nullable = false)
    private SocietyClass societyClass;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "society_member_id", nullable = false)
    private SocietyMember societyMember;

    @CreationTimestamp
    @Column(name = "enrolled_at", updatable = false)
    private LocalDateTime enrolledAt;
}
