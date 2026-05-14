package com.gullygram.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.UUID;

@Data
public class LoginOtpVerifyRequest {

    @NotNull(message = "userId is required")
    private UUID userId;

    @NotBlank(message = "OTP code is required")
    private String otpCode;
}
