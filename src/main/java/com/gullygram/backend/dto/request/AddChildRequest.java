package com.gullygram.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class AddChildRequest {
    @NotBlank(message = "Child name is required")
    private String realName;
    /** Optional parent phone/email the coach noted. */
    private String contact;
}
