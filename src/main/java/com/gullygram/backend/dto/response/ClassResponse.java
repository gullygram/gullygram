package com.gullygram.backend.dto.response;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class ClassResponse {
    private UUID id;
    private UUID societyId;
    private UUID sportId;
    private String name;
    private String dayOfWeek;
    private LocalTime startTime;
    private LocalTime endTime;
    private Integer maxStudents;
    private UUID coachId;
    private String coachName;
    private Integer enrollmentCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // Batch fields (set via setters after build()).
    private List<String> daysOfWeek = new ArrayList<>();
    private List<CoachBrief> coaches = new ArrayList<>();
    private Integer studentCount;

    public ClassResponse() {}

    public ClassResponse(UUID id, UUID societyId, UUID sportId, String name, String dayOfWeek,
                        LocalTime startTime, LocalTime endTime, Integer maxStudents, UUID coachId,
                        String coachName, Integer enrollmentCount, LocalDateTime createdAt, LocalDateTime updatedAt) {
        this.id = id;
        this.societyId = societyId;
        this.sportId = sportId;
        this.name = name;
        this.dayOfWeek = dayOfWeek;
        this.startTime = startTime;
        this.endTime = endTime;
        this.maxStudents = maxStudents;
        this.coachId = coachId;
        this.coachName = coachName;
        this.enrollmentCount = enrollmentCount;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getSocietyId() { return societyId; }
    public void setSocietyId(UUID societyId) { this.societyId = societyId; }

    public UUID getSportId() { return sportId; }
    public void setSportId(UUID sportId) { this.sportId = sportId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDayOfWeek() { return dayOfWeek; }
    public void setDayOfWeek(String dayOfWeek) { this.dayOfWeek = dayOfWeek; }

    public LocalTime getStartTime() { return startTime; }
    public void setStartTime(LocalTime startTime) { this.startTime = startTime; }

    public LocalTime getEndTime() { return endTime; }
    public void setEndTime(LocalTime endTime) { this.endTime = endTime; }

    public Integer getMaxStudents() { return maxStudents; }
    public void setMaxStudents(Integer maxStudents) { this.maxStudents = maxStudents; }

    public UUID getCoachId() { return coachId; }
    public void setCoachId(UUID coachId) { this.coachId = coachId; }

    public String getCoachName() { return coachName; }
    public void setCoachName(String coachName) { this.coachName = coachName; }

    public Integer getEnrollmentCount() { return enrollmentCount; }
    public void setEnrollmentCount(Integer enrollmentCount) { this.enrollmentCount = enrollmentCount; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public List<String> getDaysOfWeek() { return daysOfWeek; }
    public void setDaysOfWeek(List<String> daysOfWeek) { this.daysOfWeek = daysOfWeek; }

    public List<CoachBrief> getCoaches() { return coaches; }
    public void setCoaches(List<CoachBrief> coaches) { this.coaches = coaches; }

    public Integer getStudentCount() { return studentCount; }
    public void setStudentCount(Integer studentCount) { this.studentCount = studentCount; }

    public static class CoachBrief {
        private UUID userId;
        private String name;
        private String role;
        public CoachBrief() {}
        public CoachBrief(UUID userId, String name, String role) {
            this.userId = userId; this.name = name; this.role = role;
        }
        public UUID getUserId() { return userId; }
        public void setUserId(UUID userId) { this.userId = userId; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getRole() { return role; }
        public void setRole(String role) { this.role = role; }
    }

    public static ClassResponseBuilder builder() {
        return new ClassResponseBuilder();
    }

    public static class ClassResponseBuilder {
        private UUID id;
        private UUID societyId;
        private UUID sportId;
        private String name;
        private String dayOfWeek;
        private LocalTime startTime;
        private LocalTime endTime;
        private Integer maxStudents;
        private UUID coachId;
        private String coachName;
        private Integer enrollmentCount;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;

        public ClassResponseBuilder id(UUID id) { this.id = id; return this; }
        public ClassResponseBuilder societyId(UUID societyId) { this.societyId = societyId; return this; }
        public ClassResponseBuilder sportId(UUID sportId) { this.sportId = sportId; return this; }
        public ClassResponseBuilder name(String name) { this.name = name; return this; }
        public ClassResponseBuilder dayOfWeek(String dayOfWeek) { this.dayOfWeek = dayOfWeek; return this; }
        public ClassResponseBuilder startTime(LocalTime startTime) { this.startTime = startTime; return this; }
        public ClassResponseBuilder endTime(LocalTime endTime) { this.endTime = endTime; return this; }
        public ClassResponseBuilder maxStudents(Integer maxStudents) { this.maxStudents = maxStudents; return this; }
        public ClassResponseBuilder coachId(UUID coachId) { this.coachId = coachId; return this; }
        public ClassResponseBuilder coachName(String coachName) { this.coachName = coachName; return this; }
        public ClassResponseBuilder enrollmentCount(Integer enrollmentCount) { this.enrollmentCount = enrollmentCount; return this; }
        public ClassResponseBuilder createdAt(LocalDateTime createdAt) { this.createdAt = createdAt; return this; }
        public ClassResponseBuilder updatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; return this; }

        public ClassResponse build() {
            return new ClassResponse(id, societyId, sportId, name, dayOfWeek, startTime, endTime,
                    maxStudents, coachId, coachName, enrollmentCount, createdAt, updatedAt);
        }
    }
}
