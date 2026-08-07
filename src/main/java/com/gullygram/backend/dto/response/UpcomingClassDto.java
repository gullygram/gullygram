package com.gullygram.backend.dto.response;

import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

public class UpcomingClassDto {
    private UUID classId;
    private String className;
    private String dayOfWeek;
    private LocalTime startTime;
    private LocalTime endTime;
    private List<String> coachNames;
    private Integer enrollmentCount;
    private Integer maxStudents;

    public UpcomingClassDto() {}

    public UpcomingClassDto(UUID classId, String className, String dayOfWeek, LocalTime startTime, LocalTime endTime, List<String> coachNames, Integer enrollmentCount, Integer maxStudents) {
        this.classId = classId;
        this.className = className;
        this.dayOfWeek = dayOfWeek;
        this.startTime = startTime;
        this.endTime = endTime;
        this.coachNames = coachNames;
        this.enrollmentCount = enrollmentCount;
        this.maxStudents = maxStudents;
    }

    public UUID getClassId() { return classId; }
    public void setClassId(UUID classId) { this.classId = classId; }

    public String getClassName() { return className; }
    public void setClassName(String className) { this.className = className; }

    public String getDayOfWeek() { return dayOfWeek; }
    public void setDayOfWeek(String dayOfWeek) { this.dayOfWeek = dayOfWeek; }

    public LocalTime getStartTime() { return startTime; }
    public void setStartTime(LocalTime startTime) { this.startTime = startTime; }

    public LocalTime getEndTime() { return endTime; }
    public void setEndTime(LocalTime endTime) { this.endTime = endTime; }

    public List<String> getCoachNames() { return coachNames; }
    public void setCoachNames(List<String> coachNames) { this.coachNames = coachNames; }

    public Integer getEnrollmentCount() { return enrollmentCount; }
    public void setEnrollmentCount(Integer enrollmentCount) { this.enrollmentCount = enrollmentCount; }

    public Integer getMaxStudents() { return maxStudents; }
    public void setMaxStudents(Integer maxStudents) { this.maxStudents = maxStudents; }

    public static UpcomingClassDtoBuilder builder() {
        return new UpcomingClassDtoBuilder();
    }

    public static class UpcomingClassDtoBuilder {
        private UUID classId;
        private String className;
        private String dayOfWeek;
        private LocalTime startTime;
        private LocalTime endTime;
        private List<String> coachNames;
        private Integer enrollmentCount;
        private Integer maxStudents;

        public UpcomingClassDtoBuilder classId(UUID classId) { this.classId = classId; return this; }
        public UpcomingClassDtoBuilder className(String className) { this.className = className; return this; }
        public UpcomingClassDtoBuilder dayOfWeek(String dayOfWeek) { this.dayOfWeek = dayOfWeek; return this; }
        public UpcomingClassDtoBuilder startTime(LocalTime startTime) { this.startTime = startTime; return this; }
        public UpcomingClassDtoBuilder endTime(LocalTime endTime) { this.endTime = endTime; return this; }
        public UpcomingClassDtoBuilder coachNames(List<String> coachNames) { this.coachNames = coachNames; return this; }
        public UpcomingClassDtoBuilder enrollmentCount(Integer enrollmentCount) { this.enrollmentCount = enrollmentCount; return this; }
        public UpcomingClassDtoBuilder maxStudents(Integer maxStudents) { this.maxStudents = maxStudents; return this; }

        public UpcomingClassDto build() {
            return new UpcomingClassDto(classId, className, dayOfWeek, startTime, endTime, coachNames, enrollmentCount, maxStudents);
        }
    }
}
