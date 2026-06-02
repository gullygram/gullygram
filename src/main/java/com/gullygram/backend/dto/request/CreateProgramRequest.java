package com.gullygram.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class CreateProgramRequest {
    @NotBlank(message = "Program name is required")
    private String name;

    private String description;
    private String level;
}
