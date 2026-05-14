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
}
