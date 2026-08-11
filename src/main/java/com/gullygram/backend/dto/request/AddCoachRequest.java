package com.gullygram.backend.dto.request;

import com.gullygram.backend.entity.AcademyStaff;
import lombok.Data;

import java.util.UUID;

/**
 * Add a coach to an academy. Identify the user by id (preferred) or by the
 * email they signed up with. Role defaults to COACH.
 */
@Data
public class AddCoachRequest {
    private UUID userId;
    private String email;
    private AcademyStaff.StaffRole role = AcademyStaff.StaffRole.COACH;
}
