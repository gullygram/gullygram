package com.gullygram.backend.entity;

import jakarta.persistence.*;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** A sport offered by a society: name + logo + class count. */
@Entity
@Table(name = "society_sports")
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
    private Integer classCount = 0;

    /**
     * The progression ladder for this sport, ordered by position. Empty means no
     * ladder — coaches can still mark attendance, they just have nothing to
     * promote through.
     */
    @OneToMany(mappedBy = "societySport", cascade = CascadeType.ALL, orphanRemoval = true,
        fetch = FetchType.LAZY)
    @jakarta.persistence.OrderBy("position ASC")
    private List<SocietySportStage> stages = new ArrayList<>();

    public SocietySport() {}

    public SocietySport(UUID id, Society society, String name, String logoUrl, Integer classCount, List<SocietySportStage> stages) {
        this.id = id;
        this.society = society;
        this.name = name;
        this.logoUrl = logoUrl;
        this.classCount = classCount;
        this.stages = stages;
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public Society getSociety() { return society; }
    public void setSociety(Society society) { this.society = society; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getLogoUrl() { return logoUrl; }
    public void setLogoUrl(String logoUrl) { this.logoUrl = logoUrl; }

    public Integer getClassCount() { return classCount; }
    public void setClassCount(Integer classCount) { this.classCount = classCount; }

    public List<SocietySportStage> getStages() { return stages; }
    public void setStages(List<SocietySportStage> stages) { this.stages = stages; }

    public static SocietySportBuilder builder() {
        return new SocietySportBuilder();
    }

    public static class SocietySportBuilder {
        private UUID id;
        private Society society;
        private String name;
        private String logoUrl;
        private Integer classCount = 0;
        private List<SocietySportStage> stages = new ArrayList<>();

        public SocietySportBuilder id(UUID id) { this.id = id; return this; }
        public SocietySportBuilder society(Society society) { this.society = society; return this; }
        public SocietySportBuilder name(String name) { this.name = name; return this; }
        public SocietySportBuilder logoUrl(String logoUrl) { this.logoUrl = logoUrl; return this; }
        public SocietySportBuilder classCount(Integer classCount) { this.classCount = classCount; return this; }
        public SocietySportBuilder stages(List<SocietySportStage> stages) { this.stages = stages; return this; }

        public SocietySport build() {
            return new SocietySport(id, society, name, logoUrl, classCount, stages);
        }
    }

    @Override
    public String toString() {
        return "SocietySport{" +
                "id=" + id +
                ", name='" + name + '\'' +
                ", logoUrl='" + logoUrl + '\'' +
                ", classCount=" + classCount +
                '}';
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof SocietySport)) return false;
        SocietySport that = (SocietySport) o;
        return id != null && id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return id != null ? id.hashCode() : 0;
    }
}
