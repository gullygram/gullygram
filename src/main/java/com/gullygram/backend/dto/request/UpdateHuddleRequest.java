package com.gullygram.backend.dto.request;

import com.gullygram.backend.entity.Huddle;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class UpdateHuddleRequest {

    @NotBlank(message = "Title is required")
    private String title;

    private String description;

    @NotNull(message = "Start time is required")
    private LocalDateTime startTime;

    @NotNull(message = "End time is required")
    private LocalDateTime endTime;

    @NotBlank(message = "Location name is required")
    private String locationName;

    @Min(value = 2, message = "Minimum 2 participants")
    @Max(value = 100, message = "Maximum 100 participants")
    private int maxParticipants;

    @NotNull(message = "Gender filter is required")
    private Huddle.GenderFilter genderFilter;

    private String photoUrl;
    private String externalLink;
    private BigDecimal entryFee;

    /** Venue to reserve at the new time. Null keeps the current one; the court is re-checked + moved. */
    private java.util.UUID facilityId;
}
