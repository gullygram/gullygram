package com.gullygram.backend.dto.response;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Weekly leaderboard for a single circle.
 *
 * <p><b>Primary lane:</b> {@code crew} — the "This Week's Active Crew" view that
 * combines streak + huddle attendance with an inclusive identity label per user
 * (On Fire / Community Regular / Welcome Back / New Face / Weekend Warrior /
 * Consistent / Showed Up). This is what the UI renders.
 *
 * <p>The legacy lanes ({@code distance}, {@code pace}, {@code attendance},
 * {@code streak}) are still populated server-side for backwards compatibility
 * with any client pinned to an older shape, but the current frontend no longer
 * reads them. They can be removed in a follow-up cleanup once we confirm zero
 * readers.
 */
@Data
@Builder
public class LeaderboardResponse {

    /** ISO Monday that bounds this week's window. */
    private LocalDate weekStart;
    private LocalDate weekEnd;

    /** Primary lane — inclusive, label-driven Crew view. */
    private List<CrewRow> crew;

    /** @deprecated use {@link #crew}. Kept for client backwards compatibility. */
    @Deprecated
    private List<Row> distance;
    /** @deprecated use {@link #crew}. */
    @Deprecated
    private List<Row> pace;
    /** @deprecated use {@link #crew}. */
    @Deprecated
    private List<Row> attendance;
    /** @deprecated use {@link #crew}. */
    @Deprecated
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

    /**
     * One row on the Crew lane. Every user that lands here is guaranteed a
     * label — {@link #label} is never null, because the leaderboard already
     * filters to users with {@code streak > 0 OR huddlesThisWeek > 0} and
     * {@code SHOWED_UP} is the floor.
     */
    @Data
    @Builder
    public static class CrewRow {
        private int rank;
        private UUID userId;
        private String alias;
        private String avatarUrl;
        private int streakDays;
        private int huddlesThisWeek;
        /** Machine-readable label key, e.g. {@code "ON_FIRE"}. Never null. */
        private String label;
        /** Display emoji, e.g. {@code "🔥"}. Never null. */
        private String labelEmoji;
        /** Display text, e.g. {@code "On Fire"}. Never null. */
        private String labelText;
    }
}
