package com.gullygram.backend.dto.request;

import com.gullygram.backend.entity.SocietyMember;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/** Change a roster member's status: TRIAL → ENROLLED, or either → INACTIVE. */
@Data
public class UpdateSocietyMemberPayload {

    @NotNull(message = "Status is required")
    private SocietyMember.Status status;
}
