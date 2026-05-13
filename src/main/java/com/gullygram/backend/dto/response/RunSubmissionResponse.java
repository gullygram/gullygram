package com.gullygram.backend.dto.response;

import com.gullygram.backend.entity.HuddleParticipant;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Echo of a stored post-run submission. Used by the submission endpoint
 * (so the client can render confirmation immediately) and as the per-runner
 * row inside the leaderboard response.
 */
@Data
@Builder
public class RunSubmissionResponse {
    private UUID huddleId;
    private UUID userId;
    /** Display alias of the runner — convenience for client list rendering. */
    private String userAlias;
    private BigDecimal distanceKm;
    private Integer durationSeconds;
    private Integer paceSecondsPerKm;
    private HuddleParticipant.RunSource source;
    private String stravaUrl;
    private LocalDateTime submittedAt;
}
