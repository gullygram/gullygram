package com.gullygram.backend.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Admin create/update payload for a coach. Create provisions the COACH login
 * account (email + password chosen by the admin, shared with the coach).
 * On update, email is ignored and password is optional (set to reset it).
 * Sports are tagged from the assigned societies' sports (societySportIds).
 */
@Data
public class CoachRequest {

    @NotBlank(message = "Coach name is required")
    @Size(min = 2, max = 100, message = "Coach name must be between 2 and 100 characters")
    private String name;

    @Email(message = "Invalid email format")
    private String email; // required on create (checked in service), ignored on update

    @Size(min = 6, message = "Password must be at least 6 characters")
    private String password; // required on create, optional on update (reset)

    // Display details (admin-entered) shown on the society home.
    @Size(max = 500)
    private String photoUrl;

    private Integer experienceYears;

    // Societies this coach is assigned to. Replaces the set on update.
    private List<UUID> societyIds = new ArrayList<>();

    // Society sports this coach coaches (tagged). Replaces the set on update.
    private List<UUID> societySportIds = new ArrayList<>();

    // Coach-level certification/achievement documents. Replaces the list on update.
    @Valid
    private List<DocumentEntry> documents = new ArrayList<>();

    @Data
    public static class DocumentEntry {
        @Size(max = 120)
        private String name;

        @NotBlank(message = "Document URL is required")
        @Size(max = 500)
        private String url; // URL returned by /api/media/upload
    }
}
