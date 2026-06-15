package com.gullygram.backend.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class BookSlotRequest {
    @NotNull
    private LocalDateTime startTime;
    @NotNull
    private LocalDateTime endTime;
    /** True → create a coaching session (huddle) on the facility (operators only). */
    private boolean asSession = false;
    private String title;   // session title when asSession
}
