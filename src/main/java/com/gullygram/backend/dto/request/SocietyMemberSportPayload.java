package com.gullygram.backend.dto.request;

import com.gullygram.backend.entity.SocietyMember;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.UUID;

/** Put a person who is already in this society onto another of its sports. */
@Data
public class SocietyMemberSportPayload {

    @NotNull(message = "Sport is required")
    private UUID societySportId;

    private SocietyMember.Status status;
}
