package com.gullygram.backend.entity;

import jakarta.persistence.*;

import java.time.LocalTime;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "society_class")
public class SocietyClass {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "society_id", nullable = false)
    private Society society;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sport_id", nullable = false)
    private SocietySport societySport;

    @Column(nullable = false, length = 255)
    private String name;

    @Column(name = "day_of_week", nullable = false, length = 10)
    private String dayOfWeek;

    /** Multi-day frequency, comma-separated (e.g. "MONDAY,WEDNESDAY,FRIDAY").
     *  {@link #dayOfWeek} stays populated with the first day for backward compat. */
    @Column(name = "days_of_week", length = 80)
    private String daysOfWeek;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Column(name = "max_students")
    private Integer maxStudents;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "coach_id")
    private User coach;

    @OneToMany(mappedBy = "societyClass", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<SocietyClassSession> sessions = new ArrayList<>();

    @Column(nullable = false)
    private Boolean deleted = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public SocietyClass() {}

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public Society getSociety() { return society; }
    public void setSociety(Society society) { this.society = society; }

    public SocietySport getSocietySport() { return societySport; }
    public void setSocietySport(SocietySport societySport) { this.societySport = societySport; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDayOfWeek() { return dayOfWeek; }
    public void setDayOfWeek(String dayOfWeek) { this.dayOfWeek = dayOfWeek; }

    public String getDaysOfWeek() { return daysOfWeek; }
    public void setDaysOfWeek(String daysOfWeek) { this.daysOfWeek = daysOfWeek; }

    public LocalTime getStartTime() { return startTime; }
    public void setStartTime(LocalTime startTime) { this.startTime = startTime; }

    public LocalTime getEndTime() { return endTime; }
    public void setEndTime(LocalTime endTime) { this.endTime = endTime; }

    public Integer getMaxStudents() { return maxStudents; }
    public void setMaxStudents(Integer maxStudents) { this.maxStudents = maxStudents; }

    public User getCoach() { return coach; }
    public void setCoach(User coach) { this.coach = coach; }

    public List<SocietyClassSession> getSessions() { return sessions; }
    public void setSessions(List<SocietyClassSession> sessions) { this.sessions = sessions; }

    public Boolean getDeleted() { return deleted; }
    public void setDeleted(Boolean deleted) { this.deleted = deleted; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (deleted == null) deleted = false;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public static SocietyClassBuilder builder() {
        return new SocietyClassBuilder();
    }

    public static class SocietyClassBuilder {
        private UUID id;
        private Society society;
        private SocietySport societySport;
        private String name;
        private String dayOfWeek;
        private String daysOfWeek;
        private LocalTime startTime;
        private LocalTime endTime;
        private Integer maxStudents;
        private User coach;
        private List<SocietyClassSession> sessions;
        private Boolean deleted;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;

        public SocietyClassBuilder id(UUID id) { this.id = id; return this; }
        public SocietyClassBuilder society(Society society) { this.society = society; return this; }
        public SocietyClassBuilder societySport(SocietySport societySport) { this.societySport = societySport; return this; }
        public SocietyClassBuilder name(String name) { this.name = name; return this; }
        public SocietyClassBuilder dayOfWeek(String dayOfWeek) { this.dayOfWeek = dayOfWeek; return this; }
        public SocietyClassBuilder daysOfWeek(String daysOfWeek) { this.daysOfWeek = daysOfWeek; return this; }
        public SocietyClassBuilder startTime(LocalTime startTime) { this.startTime = startTime; return this; }
        public SocietyClassBuilder endTime(LocalTime endTime) { this.endTime = endTime; return this; }
        public SocietyClassBuilder maxStudents(Integer maxStudents) { this.maxStudents = maxStudents; return this; }
        public SocietyClassBuilder coach(User coach) { this.coach = coach; return this; }
        public SocietyClassBuilder sessions(List<SocietyClassSession> sessions) { this.sessions = sessions; return this; }
        public SocietyClassBuilder deleted(Boolean deleted) { this.deleted = deleted; return this; }
        public SocietyClassBuilder createdAt(LocalDateTime createdAt) { this.createdAt = createdAt; return this; }
        public SocietyClassBuilder updatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; return this; }

        public SocietyClass build() {
            SocietyClass sc = new SocietyClass();
            sc.id = this.id;
            sc.society = this.society;
            sc.societySport = this.societySport;
            sc.name = this.name;
            sc.dayOfWeek = this.dayOfWeek;
            sc.daysOfWeek = this.daysOfWeek;
            sc.startTime = this.startTime;
            sc.endTime = this.endTime;
            sc.maxStudents = this.maxStudents;
            sc.coach = this.coach;
            sc.sessions = this.sessions != null ? this.sessions : new ArrayList<>();
            sc.deleted = this.deleted != null ? this.deleted : false;
            sc.createdAt = this.createdAt;
            sc.updatedAt = this.updatedAt;
            return sc;
        }
    }
}
