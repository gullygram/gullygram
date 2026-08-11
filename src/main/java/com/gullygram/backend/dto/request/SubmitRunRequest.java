package com.gullygram.backend.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

import java.math.BigDecimal;

/**
 * Post-huddle run submission. A submitter must provide enough information
 * for the leaderboard math: either a Strava URL (with typed numbers
 * alongside for v0; Strava OAuth auto-import comes later) or distance +
 * duration typed manually. The service enforces "at least one of these
 * paths is fully populated" at runtime.
 *
 * <p>Bounds are deliberately generous — the goal is to catch typos and
 * obvious garbage, not to police anyone's pace.
 */
@Data
public class SubmitRunRequest {

    /**
     * Public Strava activity URL, e.g. {@code https://www.strava.com/activities/12345}.
     * Parsed for activity id; the URL itself is stored as a reference link
     * for the recap card.
     */
    private String stravaUrl;

    /** Distance in kilometers. Required when no Strava URL is provided. */
    @DecimalMin(value = "0.1", message = "Distance must be at least 0.1 km")
    @DecimalMax(value = "300.0", message = "Distance must be 300 km or less")
    private BigDecimal distanceKm;

    /** Total moving time in seconds. Required when no Strava URL is provided. */
    @Min(value = 30, message = "Duration must be at least 30 seconds")
    @Max(value = 86_400, message = "Duration must be under 24 hours")
    private Integer durationSeconds;
}
