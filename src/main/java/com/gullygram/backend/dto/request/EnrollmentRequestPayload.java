package com.gullygram.backend.dto.request;

import com.gullygram.backend.entity.EnrollmentRequest;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;
import java.util.UUID;

/** Demo/enroll request from the society home. */
@Data
public class EnrollmentRequestPayload {

    @NotBlank(message = "Sport is required")
    private String sportName;

    @NotNull(message = "Request type is required")
    private EnrollmentRequest.Type type; // DEMO | ENROLL

    @NotEmpty(message = "Select at least one member")
    private List<UUID> memberIds;
}
