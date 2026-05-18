package com.gullygram.backend.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class CreateCircleRequest {
    @NotBlank(message = "Circle name is required")
    private String name;

    @NotBlank(message = "Description is required")
    private String description;

    @JsonProperty("isPublic")
    private boolean isPublic = true;
    
    private BigDecimal pricePerMonth = BigDecimal.ZERO;

    /** Coach WhatsApp DM number — required when the circle is paid. */
    private String coachWhatsappNumber;

    /** Free trial sessions for a paid circle (1–3). Ignored for free circles. */
    private Integer trialSessionsAllowed = 1;

    private String coachBankAccountHolder;
    private String coachBankAccountNumber;
    private String coachBankIfsc;

    private String communityInviteUrl;

    @NotNull(message = "Latitude is required")
    private Double lat;

    @NotNull(message = "Longitude is required")
    private Double lon;
}
