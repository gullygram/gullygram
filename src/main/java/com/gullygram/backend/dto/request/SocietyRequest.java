package com.gullygram.backend.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Create/update payload for an admin-managed society, including its sports. */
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

    @Valid
    private List<SportEntry> sports = new ArrayList<>();

    /** A sport offered by the society. id present → update existing; absent → new. */
    @Data
    public static class SportEntry {
        private UUID id;

        @NotBlank(message = "Sport name is required")
        @Size(max = 60)
        private String name;

        // Optional logo URL (from /api/media/upload) shown to users.
        @Size(max = 500)
        private String logoUrl;

        private Integer classCount;

        /**
         * The progression ladder for this sport, in order. Null leaves an existing
         * ladder untouched; an empty list clears it. Stored as names, so renaming
         * a rung never silently relabels the children already on it.
         */
        private java.util.List<String> stages;
    }
}
