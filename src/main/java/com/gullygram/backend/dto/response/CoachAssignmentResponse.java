package com.gullygram.backend.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CoachAssignmentResponse {
    private UUID coachId;
    private String coachName;
    private UUID societyId;
    private String societyName;
    private List<SportAssignment> assignedSports;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SportAssignment {
        private UUID sportId;
        private String sportName;
        private int classCount;
    }
}
