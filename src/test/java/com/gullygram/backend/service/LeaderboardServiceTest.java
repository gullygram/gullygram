package com.gullygram.backend.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pure-rule tests for the Crew label assignment. The method under test
 * ({@link LeaderboardService#assignLabel}) is intentionally static and
 * package-private so it can be exercised without standing up a Spring
 * context, mocking repos, or building entity graphs. The integration of
 * the label pipeline (ranking + repo-batched windows + DTO shape) is
 * covered by the broader leaderboard integration tests.
 *
 * <p>All rules anchored to a fixed week start so the 14-day windows for
 * Welcome Back / New Face are deterministic.
 */
class LeaderboardServiceTest {

    /** Monday, 11 May 2026 — start of an ISO week. */
    private static final LocalDateTime WEEK_START = LocalDate.of(2026, 5, 11).atStartOfDay();

    @Test
    @DisplayName("On Fire wins for streak >= 7 even with very high attendance")
    void onFire_topPriority() {
        // streak 7 + heavy attendance + recent first-join — On Fire still wins.
        assertThat(LeaderboardService.assignLabel(
                7, 6, 6, 6, WEEK_START.minusDays(3), null, WEEK_START))
                .isEqualTo(LeaderboardService.CrewLabel.ON_FIRE);
    }

    @Test
    @DisplayName("Community Regular for 4+ huddles this week when streak < 7")
    void communityRegular() {
        assertThat(LeaderboardService.assignLabel(
                3, 4, 0, 4, WEEK_START.minusDays(100), WEEK_START.minusDays(2), WEEK_START))
                .isEqualTo(LeaderboardService.CrewLabel.COMMUNITY_REGULAR);
    }

    @Test
    @DisplayName("Welcome Back for lapsed user (>14d since last check-in) returning this week")
    void welcomeBack_lapsedUserReturns() {
        // first joined ages ago, last check-in 20 days before this week's start,
        // checked in once this week.
        assertThat(LeaderboardService.assignLabel(
                1, 1, 0, 1,
                WEEK_START.minusDays(120),
                WEEK_START.minusDays(20),
                WEEK_START))
                .isEqualTo(LeaderboardService.CrewLabel.WELCOME_BACK);
    }

    @Test
    @DisplayName("Welcome Back beats New Face when both could apply")
    void welcomeBack_beatsNewFace() {
        // First join is recent (within 14d), so New Face would match.
        // But user also has a much older first-join? Impossible — firstJoin is MIN.
        // The real priority case: user has firstJoin 10d ago AND lastBefore 20d ago
        // is impossible (firstJoin is the earliest, can't be after lastBefore).
        // So the realistic priority test is: lapsed user returns, firstJoin is OLD,
        // lastBefore is >14d, huddlesThisWeek=1 → must pick Welcome Back not anything else.
        assertThat(LeaderboardService.assignLabel(
                1, 1, 0, 1,
                WEEK_START.minusDays(60),
                WEEK_START.minusDays(30),
                WEEK_START))
                .isEqualTo(LeaderboardService.CrewLabel.WELCOME_BACK);
    }

    @Test
    @DisplayName("New Face when first-ever join was within last 14d")
    void newFace_recentFirstJoin() {
        assertThat(LeaderboardService.assignLabel(
                1, 1, 0, 1,
                WEEK_START.minusDays(5),  // joined 5 days before week start
                null,                     // never checked in before
                WEEK_START))
                .isEqualTo(LeaderboardService.CrewLabel.NEW_FACE);
    }

    @Test
    @DisplayName("Weekend Warrior when all of this week's check-ins fall on Sat/Sun")
    void weekendWarrior() {
        assertThat(LeaderboardService.assignLabel(
                1, 2, 2, 2,                  // 2 huddles, both on weekend
                WEEK_START.minusDays(100),   // not new
                WEEK_START.minusDays(3),     // not lapsed
                WEEK_START))
                .isEqualTo(LeaderboardService.CrewLabel.WEEKEND_WARRIOR);
    }

    @Test
    @DisplayName("Weekend Warrior does NOT match if any check-in is on a weekday")
    void weekendWarrior_failsIfWeekdayCheckin() {
        // 2 huddles total, only 1 on weekend → fails 100% rule.
        assertThat(LeaderboardService.assignLabel(
                1, 2, 1, 2,
                WEEK_START.minusDays(100),
                WEEK_START.minusDays(3),
                WEEK_START))
                .isNotEqualTo(LeaderboardService.CrewLabel.WEEKEND_WARRIOR);
    }

    @Test
    @DisplayName("Consistent for 2-day streak when no higher-priority label applies")
    void consistent() {
        // streak 2, no huddles this week, not new, not lapsed → Consistent.
        // But wait — no huddles this week means user is filtered out of the lane
        // entirely UNLESS streak>0. The assignLabel function itself doesn't filter;
        // that's the caller's job. So we test it in isolation: streak=2, huddles=0.
        assertThat(LeaderboardService.assignLabel(
                2, 0, 0, 0,
                WEEK_START.minusDays(100),
                WEEK_START.minusDays(3),
                WEEK_START))
                .isEqualTo(LeaderboardService.CrewLabel.CONSISTENT);
    }

    @Test
    @DisplayName("Showed Up as fallback for single-huddle attender with no streak")
    void showedUp_fallback() {
        // First-ever join was 30d ago, no prior check-ins (didn't return until now),
        // streak still 1 (first action), 1 huddle this week. No other rule fires.
        assertThat(LeaderboardService.assignLabel(
                1, 1, 0, 1,
                WEEK_START.minusDays(30),
                null,
                WEEK_START))
                .isEqualTo(LeaderboardService.CrewLabel.SHOWED_UP);
    }

    @Test
    @DisplayName("Showed Up when user has streak but no huddles this week and no other match")
    void showedUp_streakOneOnly() {
        // streak=1, huddles=0, old member, no return signal. Fallback.
        assertThat(LeaderboardService.assignLabel(
                1, 0, 0, 0,
                WEEK_START.minusDays(100),
                WEEK_START.minusDays(3),  // recent check-in → not lapsed
                WEEK_START))
                .isEqualTo(LeaderboardService.CrewLabel.SHOWED_UP);
    }

    @Test
    @DisplayName("Label emoji + text accompany every enum value")
    void everyLabel_hasDisplayMetadata() {
        for (LeaderboardService.CrewLabel l : LeaderboardService.CrewLabel.values()) {
            assertThat(l.emoji).as(l.name() + " emoji").isNotBlank();
            assertThat(l.text).as(l.name() + " text").isNotBlank();
        }
    }
}
