package com.gullygram.backend.dto.request;

import jakarta.validation.constraints.NotNull;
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
public class CoachSportAssignmentRequest {
    @NotNull(message = "Coach ID is required")
    private UUID coachId;

    @NotNull(message = "Society ID is required")
    private UUID societyId;

    @NotNull(message = "Sport IDs are required")
    private List<UUID> sportIds; // List of society_sport IDs to assign
}
