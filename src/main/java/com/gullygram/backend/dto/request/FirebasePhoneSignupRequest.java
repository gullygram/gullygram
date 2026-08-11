package com.gullygram.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class FirebasePhoneSignupRequest {

    @NotBlank(message = "Firebase ID token is required")
    private String idToken;

    @NotBlank(message = "Alias is required")
    @Size(min = 3, max = 50, message = "Alias must be between 3 and 50 characters")
    @Pattern(regexp = "^[a-zA-Z0-9_]+$", message = "Alias can only contain letters, numbers, and underscores")
    private String alias;

    @NotBlank(message = "Real name is required")
    @Size(min = 2, max = 100, message = "Real name must be between 2 and 100 characters")
    private String realName;

    // Global role chosen at signup: "USER" (default) or "COACH". ADMIN rejected.
    private String role;
}
