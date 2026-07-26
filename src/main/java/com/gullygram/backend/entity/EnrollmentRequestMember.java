package com.gullygram.backend.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.util.UUID;

/** Snapshot of a member included in an enrollment request (stable over edits). */
@Entity
@Table(name = "enrollment_request_members")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = "request")
@EqualsAndHashCode(exclude = "request")
public class EnrollmentRequestMember {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "request_id", nullable = false)
    private EnrollmentRequest request;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false)
    private Integer age;

    @Column(nullable = false, length = 10)
    private String category;
}
