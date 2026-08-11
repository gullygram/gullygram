package com.gullygram.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/** Create a residential society (the umbrella). Backed by an Academy. */
@Data
public class CreateSocietyRequest {
    @NotBlank(message = "Society name is required")
    private String name;

    private String category;
    private Double lat;
    private Double lon;
    private String bannerUrl;
}
