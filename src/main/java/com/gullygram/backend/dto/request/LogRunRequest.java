package com.gullygram.backend.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/** A member self-logging a run toward a challenge. */
@Data
public class LogRunRequest {

    @NotNull(message = "Distance is required")
    @DecimalMin(value = "0.1", message = "Distance must be at least 0.1 km")
    @DecimalMax(value = "300.0", message = "Distance must be 300 km or less")
    private BigDecimal distanceKm;

    /** Total moving time in seconds (optional, but needed for the pace check). */
    @Min(value = 30, message = "Duration must be at least 30 seconds")
    @Max(value = 86_400, message = "Duration must be under 24 hours")
    private Integer durationSeconds;
}
