package com.gullygram.backend.dto.request;

import com.gullygram.backend.entity.SocietyMember;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.UUID;

/** Admin adds someone to a society's roster directly (no app request). */
@Data
public class AddSocietyMemberPayload {

    @NotNull(message = "Sport is required")
    private UUID societySportId;

    @NotBlank(message = "Name is required")
    private String name;

    @NotNull(message = "Age is required")
    @Min(value = 1, message = "Age must be at least 1")
    @Max(value = 120, message = "Age must be 120 or less")
    private Integer age;

    /** Optional. Matched against existing accounts to link a guardian straight away. */
    private String parentPhone;

    /** Defaults to ENROLLED — someone added by hand is usually an existing student. */
    private SocietyMember.Status status;

    /**
     * Set after the caller has seen the duplicate candidates and confirmed this
     * really is a different person with the same name and age.
     */
    private boolean force;
}
