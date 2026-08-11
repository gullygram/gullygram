package com.gullygram.backend.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class SignupRequest {
    
    @Email(message = "Invalid email format")
    private String email;
    
    @Pattern(regexp = "^\\+?[1-9]\\d{9,14}$", message = "Invalid phone number")
    private String phone;
    
    @Size(min = 6, message = "Password must be at least 6 characters")
    private String password;
    
    // No alias at signup — it is always auto-generated from the email/name.
    // Users can rename it later from their profile.

    @NotBlank(message = "Real name is required")
    @Size(min = 2, max = 100, message = "Real name must be between 2 and 100 characters")
    private String realName;

    // Company Registration Fields
    private String accountType; // "INDIVIDUAL" or "COMPANY"
    private String marketingCategory;

    // Global role chosen at signup: "USER" (default) or "COACH". ADMIN rejected.
    private String role;
}
