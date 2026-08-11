package com.gullygram.backend.dto.request;

import com.gullygram.backend.entity.Huddle;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** A repeating session schedule for a batch (e.g. MWF 7 AM). */
@Data
public class CreateSeriesRequest {

    @NotNull
    private UUID circleId;

    @NotBlank
    private String title;

    private String description;

    @NotNull
    private Double lat;

    @NotNull
    private Double lon;

    private String locationName;

    /** Local time of day, "HH:mm". */
    @NotBlank
    @Pattern(regexp = "^([01]\\d|2[0-3]):[0-5]\\d$", message = "startTimeLocal must be HH:mm")
    private String startTimeLocal;

    private Integer durationMinutes = 60;

    /** Mon..Sun bitmask, e.g. "1010100" = Mon/Wed/Fri. */
    @NotBlank
    @Pattern(regexp = "^[01]{7}$", message = "daysOfWeek must be 7 chars of 0/1 (Mon..Sun)")
    private String daysOfWeek;

    @NotNull
    private LocalDate startDate;

    /** Optional end of the recurrence; null = open-ended. */
    private LocalDate endDate;

    private Integer maxParticipants = 30;

    private Huddle.GenderFilter genderFilter = Huddle.GenderFilter.EVERYONE;

    private UUID hostUserId;

    private BigDecimal entryFee;

    /** Optional saved route copied onto each generated session. */
    private UUID routeId;

    /** Optional facility — each generated session reserves the slot on it. */
    private UUID facilityId;
}
