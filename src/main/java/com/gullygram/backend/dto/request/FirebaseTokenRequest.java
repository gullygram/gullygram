package com.gullygram.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class FirebaseTokenRequest {

    @NotBlank(message = "Firebase ID token is required")
    private String idToken;

    // Only used when Google sign-in creates a NEW account; ignored on login.
    private String role;
}
