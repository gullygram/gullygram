package com.gullygram.backend.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.util.UUID;

/** A sport offered by a society: name + logo + class count. */
@Entity
@Table(name = "society_sports")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = "society")
@EqualsAndHashCode(exclude = "society")
public class SocietySport {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "society_id", nullable = false)
    private Society society;

    @Column(nullable = false, length = 60)
    private String name;

    @Column(name = "logo_url", length = 500)
    private String logoUrl;

    @Column(name = "class_count", nullable = false)
    @Builder.Default
    private Integer classCount = 0;
}
