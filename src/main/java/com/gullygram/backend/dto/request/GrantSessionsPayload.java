package com.gullygram.backend.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Add sessions to a member's balance. Negative removes them, which is how a
 * mis-typed grant is corrected — the original row stays in the ledger.
 */
@Data
public class GrantSessionsPayload {

    @NotNull(message = "Number of sessions is required")
    @Min(value = -500, message = "That's too large a correction")
    @Max(value = 500, message = "That's more sessions than expected")
    private Integer sessions;

    @Size(max = 200, message = "Keep the note under 200 characters")
    private String note;
}
