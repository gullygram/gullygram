package com.gullygram.backend.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthResponse {
    
    private String accessToken;
    @Builder.Default
    private String tokenType = "Bearer";
    private UUID userId;
    private String alias;
    private boolean profileComplete;
    @Builder.Default
    private boolean emailVerified = false;
    // When true, accessToken is absent — frontend must submit OTP to /api/auth/login/verify-otp
    @Builder.Default
    private boolean otpRequired = false;
    // Set by the Google sign-in endpoint: true when this call created a new account
    // (vs. logged in an existing one), so the frontend can route new users to onboarding.
    @Builder.Default
    private boolean newUser = false;
    // Global role: USER | COACH | ADMIN
    private String role;
}
