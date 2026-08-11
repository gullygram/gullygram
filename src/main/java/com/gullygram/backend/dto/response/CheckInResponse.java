package com.gullygram.backend.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class CheckInResponse {
    private int arrivalPosition;   // e.g. 5 (you were 5th to arrive)
    private int totalCheckedIn;
    private LocalDateTime checkedInAt;
    private int streakDays;
}
