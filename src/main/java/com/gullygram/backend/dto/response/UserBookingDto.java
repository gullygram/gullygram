package com.gullygram.backend.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserBookingDto {
    private UUID enrollmentId;
    private UUID classId;
    private String className;
    private String sportName;
    private String dayOfWeek;
    private LocalTime startTime;
    private LocalTime endTime;
    private String coachName;
    private String status; // ENROLLED, ATTENDED, CANCELLED
    private String bookingType; // UPCOMING, IN_PROGRESS, PAST
    private Integer enrollmentCount;
    private Integer maxStudents;

    @JsonProperty("enrolledAt")
    private String enrolledAt;
}
