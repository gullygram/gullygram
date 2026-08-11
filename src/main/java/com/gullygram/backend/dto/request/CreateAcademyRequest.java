package com.gullygram.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * Step 1 of academy registration. Bank details are optional here — they are
 * required only when the first paid batch is created, and then inherited.
 */
@Data
public class CreateAcademyRequest {
    @NotBlank(message = "Academy name is required")
    private String name;

    private String description;
    private String category;
    private String bannerUrl;

    private Double lat;
    private Double lon;

    private String bankAccountHolder;
    private String bankAccountNumber;
    private String bankIfsc;
    private String defaultWhatsappNumber;
}
