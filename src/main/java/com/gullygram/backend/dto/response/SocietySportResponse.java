package com.gullygram.backend.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** A sport supported in a society, with the caller's per-sport state. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SocietySportResponse {

    private java.util.UUID id;
    private String sportName;
    private String logoUrl;
    private int coachCount;
    private int classCount;

    /**
     * NONE | DEMO_REQUESTED | ENROLL_REQUESTED | TRIAL | ENROLLED | REJECTED
     *
     * <p>Derived from the roster first and pending requests second, so a request
     * awaiting a decision no longer reads as enrolled.
     */
    private String userState;

    /** Why the last request was declined. Set only when userState is REJECTED. */
    private String decisionNote;
}
