package com.gullygram.backend.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserClassBookingDto {
    private UUID bookingId;
    private UUID userId;
    private UUID sessionId;
    private UUID classId;
    private String className;
    private String sportName;
    private String dayOfWeek;
    private LocalTime startTime;
    private LocalTime endTime;
    private LocalDate sessionDate;
    private String coachName;
    private String bookingStatus; // CONFIRMED, CANCELLED, WAITLISTED
    private Boolean checkedIn;
    private LocalDateTime checkedInAt;
    private LocalDateTime bookedAt;
    private Integer confirmedCount;
    private Integer maxStudents;
}
