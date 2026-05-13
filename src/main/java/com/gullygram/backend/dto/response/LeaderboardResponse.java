package com.gullygram.backend.dto.response;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Weekly leaderboard for a single circle. Four ordered lanes are returned
 * in one payload so the client can render tabs without four roundtrips:
 *
 * <ul>
 *   <li>{@code distance} — sum of km this week (Strava-paste or manual).</li>
 *   <li>{@code pace}     — fastest pace this week (lower = better).</li>
 *   <li>{@code attendance} — count of huddles checked into this week.</li>
 *   <li>{@code streak}   — current daily-streak length across all of GullyGram.</li>
 * </ul>
 *
 * <p>Non-Strava members appear on the attendance/streak lanes but not on
 * distance/pace — soft-gate, not lockout.
 */
@Data
@Builder
public class LeaderboardResponse {

    /** ISO Monday that bounds this week's window. */
    private LocalDate weekStart;
    private LocalDate weekEnd;

    private List<Row> distance;
    private List<Row> pace;
    private List<Row> attendance;
    private List<Row> streak;

    @Data
    @Builder
    public static class Row {
        private int rank;
        private UUID userId;
        private String alias;
        private String avatarUrl;

        /** Set on distance lane; null elsewhere. */
        private BigDecimal totalDistanceKm;

        /** Set on pace lane (seconds per km, lower is better); null elsewhere. */
        private Integer bestPaceSecondsPerKm;

        /** Set on attendance lane; null elsewhere. */
        private Integer huddlesAttended;

        /** Set on streak lane; null elsewhere. */
        private Integer streakDays;
    }
}
