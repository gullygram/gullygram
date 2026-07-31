package com.gullygram.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** Move a roster member to a rung of their sport's ladder. */
@Data
public class PromoteStagePayload {

    @NotBlank(message = "Pick a stage")
    private String stage;

    /** Optional coach note, shown to the parent alongside the level. */
    @Size(max = 300, message = "Keep the note under 300 characters")
    private String note;
}
