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

    private String sportName;
    private int coachCount;
    private int classCount;
    private String userState; // NONE | DEMO_REQUESTED | ENROLLED
}
