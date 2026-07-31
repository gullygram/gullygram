package com.gullygram.backend.service;

import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.temporal.WeekFields;
import java.util.Collection;
import java.util.List;
import java.util.TreeSet;

/**
 * Milestone badges and attendance streaks, computed from attendance dates alone.
 *
 * <p>Nothing is stored: a badge is a fact about the attendance rows, so it needs
 * no coach effort, cannot drift, and applies retroactively — a child who already
 * has twelve sessions holds the ten-session badge the moment this ships.
 *
 * <p>Deliberately absent: attendance percentage and any "perfect attendance"
 * award. Sessions held are never recorded, so those numbers would be invented.
 */
@Component
public class SocietyBadgeCalculator {

    /** Session-count milestones, ascending. */
    private static final int[] MILESTONES = {10, 25, 50};

    private static final WeekFields WEEK = WeekFields.ISO;

    public record Badge(String code, String label, int threshold, boolean earned) {}

    public record Progress(
        int sessionsAttended,
        /** Consecutive weeks with at least one session, 0 once the run lapses. */
        int streakWeeks,
        /** Next unearned milestone, or null when all are earned. */
        Integer nextMilestone,
        List<Badge> badges
    ) {}

    public Progress compute(Collection<LocalDate> attendedDates, LocalDate today) {
        int attended = attendedDates.size();

        List<Badge> badges = new java.util.ArrayList<>();
        Integer next = null;
        for (int threshold : MILESTONES) {
            boolean earned = attended >= threshold;
            badges.add(new Badge("SESSIONS_" + threshold, threshold + " Sessions", threshold, earned));
            if (!earned && next == null) {
                next = threshold;
            }
        }

        return new Progress(attended, streakWeeks(attendedDates, today), next, badges);
    }

    /**
     * Consecutive weeks containing at least one session, counted back from the
     * most recent attended week.
     *
     * <p>Weeks rather than days because classes are not daily — a day-based
     * streak would break every weekend and mean nothing. Returns 0 when the most
     * recent attended week is older than last week: the run has lapsed, and
     * reporting a stale number as the "current streak" would be a lie.
     */
    private int streakWeeks(Collection<LocalDate> dates, LocalDate today) {
        if (dates.isEmpty()) return 0;

        TreeSet<Long> weeks = new TreeSet<>();
        for (LocalDate d : dates) {
            weeks.add(weekIndex(d));
        }

        long thisWeek = weekIndex(today);
        long latest = weeks.last();
        // One week of grace, so a streak isn't declared dead mid-week.
        if (latest < thisWeek - 1) return 0;

        int streak = 0;
        for (long w = latest; weeks.contains(w); w--) {
            streak++;
        }
        return streak;
    }

    /**
     * A monotonically increasing week number, so consecutive weeks differ by one
     * even across a year boundary. Week-of-year alone would jump from 52 to 1
     * and break the run.
     */
    private long weekIndex(LocalDate date) {
        LocalDate weekStart = date.with(WEEK.dayOfWeek(), 1);
        return weekStart.toEpochDay() / 7;
    }

    /** Exposed so callers can label locked badges without duplicating thresholds. */
    public int[] milestones() {
        return MILESTONES.clone();
    }

    static {
        // Guards the ascending assumption that nextMilestone relies on.
        for (int i = 1; i < MILESTONES.length; i++) {
            if (MILESTONES[i] <= MILESTONES[i - 1]) {
                throw new IllegalStateException("MILESTONES must be ascending");
            }
        }
    }
}
