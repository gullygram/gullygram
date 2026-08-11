package com.gullygram.backend.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ProofStatsDto {
    private int huddlesCompletedLast7Days;
    private int peopleCoordinated;
    private int activeCirclesNearby;
    private String topActivity; // e.g. "Badminton"
}
