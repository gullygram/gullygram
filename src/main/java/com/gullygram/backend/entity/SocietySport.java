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
@ToString(exclude = {"society", "stages"})
@EqualsAndHashCode(exclude = {"society", "stages"})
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

    /**
     * The progression ladder for this sport, ordered by position. Empty means no
     * ladder — coaches can still mark attendance, they just have nothing to
     * promote through.
     */
    @OneToMany(mappedBy = "societySport", cascade = CascadeType.ALL, orphanRemoval = true,
        fetch = FetchType.LAZY)
    @jakarta.persistence.OrderBy("position ASC")
    @Builder.Default
    private java.util.List<SocietySportStage> stages = new java.util.ArrayList<>();
}
