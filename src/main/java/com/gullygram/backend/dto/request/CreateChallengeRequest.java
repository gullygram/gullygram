package com.gullygram.backend.dto.request;

import com.gullygram.backend.entity.CircleChallenge;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class CreateChallengeRequest {

    @NotBlank(message = "Challenge title is required")
    private String title;

    private String description;

    /** v1 only DISTANCE is supported; defaults to it. */
    private CircleChallenge.Metric metric = CircleChallenge.Metric.DISTANCE;

    private BigDecimal goalValue;       // optional personal target
    private BigDecimal collectiveGoal;  // optional club total

    @NotNull(message = "Start date is required")
    private LocalDate startDate;

    @NotNull(message = "End date is required")
    private LocalDate endDate;

    private String reward;
}
