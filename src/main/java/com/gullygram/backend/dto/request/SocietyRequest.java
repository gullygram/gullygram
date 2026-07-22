package com.gullygram.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** Create/update payload for an admin-managed society. */
@Data
public class SocietyRequest {

    @NotBlank(message = "Society name is required")
    @Size(max = 120, message = "Society name must be at most 120 characters")
    private String name;

    @NotBlank(message = "Full address is required")
    private String fullAddress;

    // Optional — URL returned by /api/media/upload.
    @Size(max = 500)
    private String bannerUrl;
}
