package com.gullygram.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Reject an enrollment request. The note reaches the requester, so it is
 * required — declining silently just produces a support call.
 */
@Data
public class RejectRequestPayload {

    @NotBlank(message = "A reason is required so the requester knows why")
    @Size(max = 300, message = "Keep the reason under 300 characters")
    private String note;
}
