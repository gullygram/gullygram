package com.gullygram.backend.dto.response;

import java.time.LocalDate;

public class AttendanceSummaryDto {
    private Integer totalAttended;
    private Integer totalMissed;
    private Double attendanceRate;
    private LocalDate lastAttended;
    private Integer sessionsRemaining;

    public AttendanceSummaryDto() {}

    public AttendanceSummaryDto(Integer totalAttended, Integer totalMissed, Double attendanceRate, LocalDate lastAttended, Integer sessionsRemaining) {
        this.totalAttended = totalAttended;
        this.totalMissed = totalMissed;
        this.attendanceRate = attendanceRate;
        this.lastAttended = lastAttended;
        this.sessionsRemaining = sessionsRemaining;
    }

    public Integer getTotalAttended() { return totalAttended; }
    public void setTotalAttended(Integer totalAttended) { this.totalAttended = totalAttended; }

    public Integer getTotalMissed() { return totalMissed; }
    public void setTotalMissed(Integer totalMissed) { this.totalMissed = totalMissed; }

    public Double getAttendanceRate() { return attendanceRate; }
    public void setAttendanceRate(Double attendanceRate) { this.attendanceRate = attendanceRate; }

    public LocalDate getLastAttended() { return lastAttended; }
    public void setLastAttended(LocalDate lastAttended) { this.lastAttended = lastAttended; }

    public Integer getSessionsRemaining() { return sessionsRemaining; }
    public void setSessionsRemaining(Integer sessionsRemaining) { this.sessionsRemaining = sessionsRemaining; }

    public static AttendanceSummaryDtoBuilder builder() {
        return new AttendanceSummaryDtoBuilder();
    }

    public static class AttendanceSummaryDtoBuilder {
        private Integer totalAttended;
        private Integer totalMissed;
        private Double attendanceRate;
        private LocalDate lastAttended;
        private Integer sessionsRemaining;

        public AttendanceSummaryDtoBuilder totalAttended(Integer totalAttended) { this.totalAttended = totalAttended; return this; }
        public AttendanceSummaryDtoBuilder totalMissed(Integer totalMissed) { this.totalMissed = totalMissed; return this; }
        public AttendanceSummaryDtoBuilder attendanceRate(Double attendanceRate) { this.attendanceRate = attendanceRate; return this; }
        public AttendanceSummaryDtoBuilder lastAttended(LocalDate lastAttended) { this.lastAttended = lastAttended; return this; }
        public AttendanceSummaryDtoBuilder sessionsRemaining(Integer sessionsRemaining) { this.sessionsRemaining = sessionsRemaining; return this; }

        public AttendanceSummaryDto build() {
            return new AttendanceSummaryDto(totalAttended, totalMissed, attendanceRate, lastAttended, sessionsRemaining);
        }
    }
}
