package com.gullygram.backend.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserClassEnrollmentDto {
    private UUID enrollmentId;
    private UUID userId;
    private UUID classId;
    private String className;
    private String dayOfWeek;
    private String startTime;
    private String endTime;
    private String sportName;
    private String coachName;
    private String enrollmentStatus; // ACTIVE, CANCELLED, PAUSED
    private String enrollmentType; // MANUAL, AUTO
    private LocalDateTime enrolledAt;
    private Integer activeStudentCount;
    private Integer maxStudents;
}
