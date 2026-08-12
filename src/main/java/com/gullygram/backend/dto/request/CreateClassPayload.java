package com.gullygram.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class CreateClassPayload {

    @NotBlank(message = "Class name is required")
    @Size(max = 255, message = "Class name must be under 255 characters")
    private String name;

    /** Single day (kept for backward compat). If blank, the first of {@link #daysOfWeek} is used. */
    private String dayOfWeek;

    /** Multi-day frequency, e.g. ["MONDAY","WEDNESDAY","FRIDAY"]. */
    private List<String> daysOfWeek = new ArrayList<>();

    @NotNull(message = "Start time is required")
    private LocalTime startTime;

    @NotNull(message = "End time is required")
    private LocalTime endTime;

    private Integer maxStudents;

    /** Primary/HEAD coach (kept for backward compat). */
    private UUID coachId;

    /** Additional coaches assigned to this batch. */
    private List<UUID> coachUserIds = new ArrayList<>();

    /** Society-member ids to enrol into this batch at creation. */
    private List<UUID> studentMemberIds = new ArrayList<>();

    public CreateClassPayload() {}

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDayOfWeek() { return dayOfWeek; }
    public void setDayOfWeek(String dayOfWeek) { this.dayOfWeek = dayOfWeek; }

    public List<String> getDaysOfWeek() { return daysOfWeek; }
    public void setDaysOfWeek(List<String> daysOfWeek) { this.daysOfWeek = daysOfWeek; }

    public List<UUID> getCoachUserIds() { return coachUserIds; }
    public void setCoachUserIds(List<UUID> coachUserIds) { this.coachUserIds = coachUserIds; }

    public List<UUID> getStudentMemberIds() { return studentMemberIds; }
    public void setStudentMemberIds(List<UUID> studentMemberIds) { this.studentMemberIds = studentMemberIds; }

    public LocalTime getStartTime() { return startTime; }
    public void setStartTime(LocalTime startTime) { this.startTime = startTime; }

    public LocalTime getEndTime() { return endTime; }
    public void setEndTime(LocalTime endTime) { this.endTime = endTime; }

    public Integer getMaxStudents() { return maxStudents; }
    public void setMaxStudents(Integer maxStudents) { this.maxStudents = maxStudents; }

    public UUID getCoachId() { return coachId; }
    public void setCoachId(UUID coachId) { this.coachId = coachId; }
}
