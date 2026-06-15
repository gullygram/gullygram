package com.gullygram.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class CreateFacilityRequest {
    @NotBlank(message = "Facility name is required")
    private String name;
    private String type;                 // COURT | POOL | TURF | ...
    private String openTime = "06:00";   // HH:mm
    private String closeTime = "22:00";
    private Integer slotMinutes = 60;
}
