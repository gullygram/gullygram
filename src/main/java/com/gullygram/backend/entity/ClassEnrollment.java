package com.gullygram.backend.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "class_enrollment", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"user_id", "class_id"})
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClassEnrollment {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "class_id", nullable = false)
    private SocietyClass societyClass;

    @Enumerated(EnumType.STRING)
    private Status status = Status.ENROLLED; // ENROLLED, ATTENDED, CANCELLED

    @CreationTimestamp
    private LocalDateTime enrolledAt;

    private LocalDateTime attendedAt;

    private String notes;

    public enum Status {
        ENROLLED,
        ATTENDED,
        CANCELLED
    }
}
