package com.gullygram.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class FirebaseTokenRequest {

    @NotBlank(message = "Firebase ID token is required")
    private String idToken;
}
