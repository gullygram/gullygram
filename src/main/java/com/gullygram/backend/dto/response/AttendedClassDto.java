package com.gullygram.backend.dto.response;

import java.time.LocalDate;
import java.util.UUID;

public class AttendedClassDto {
    private UUID classId;
    private String className;
    private String sportName;
    private LocalDate attendanceDate;
    private String status;
    private String coachName;

    public AttendedClassDto() {}

    public AttendedClassDto(UUID classId, String className, String sportName, LocalDate attendanceDate, String status, String coachName) {
        this.classId = classId;
        this.className = className;
        this.sportName = sportName;
        this.attendanceDate = attendanceDate;
        this.status = status;
        this.coachName = coachName;
    }

    public UUID getClassId() { return classId; }
    public void setClassId(UUID classId) { this.classId = classId; }

    public String getClassName() { return className; }
    public void setClassName(String className) { this.className = className; }

    public String getSportName() { return sportName; }
    public void setSportName(String sportName) { this.sportName = sportName; }

    public LocalDate getAttendanceDate() { return attendanceDate; }
    public void setAttendanceDate(LocalDate attendanceDate) { this.attendanceDate = attendanceDate; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getCoachName() { return coachName; }
    public void setCoachName(String coachName) { this.coachName = coachName; }

    public static AttendedClassDtoBuilder builder() {
        return new AttendedClassDtoBuilder();
    }

    public static class AttendedClassDtoBuilder {
        private UUID classId;
        private String className;
        private String sportName;
        private LocalDate attendanceDate;
        private String status;
        private String coachName;

        public AttendedClassDtoBuilder classId(UUID classId) { this.classId = classId; return this; }
        public AttendedClassDtoBuilder className(String className) { this.className = className; return this; }
        public AttendedClassDtoBuilder sportName(String sportName) { this.sportName = sportName; return this; }
        public AttendedClassDtoBuilder attendanceDate(LocalDate attendanceDate) { this.attendanceDate = attendanceDate; return this; }
        public AttendedClassDtoBuilder status(String status) { this.status = status; return this; }
        public AttendedClassDtoBuilder coachName(String coachName) { this.coachName = coachName; return this; }

        public AttendedClassDto build() {
            return new AttendedClassDto(classId, className, sportName, attendanceDate, status, coachName);
        }
    }
}
