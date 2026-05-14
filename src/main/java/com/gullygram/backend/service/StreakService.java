package com.gullygram.backend.service;

import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.UUID;

/**
 * Daily-streak engine for the home-screen "you've shown up N days in a row"
 * counter. Streaks tick on any qualifying action (RSVP, check-in, daily
 * prompt, photo) and break when the user is silent for too long.
 *
 * <h3>The rules in one place</h3>
 * <ul>
 *   <li>Acting on day N when last action was N-1 → streak += 1.</li>
 *   <li>Acting on day N when last action was N (already ticked today) → no-op.</li>
 *   <li>Acting on day N when last action was N-2 → "grace day" applies if
 *       the user hasn't used grace this ISO week. Streak += 1, grace marker
 *       moves to N-1.</li>
 *   <li>Acting on day N after a longer gap, OR after grace is unavailable
 *       → streak resets to 1 (today still counts as a fresh start).</li>
 *   <li>{@link StreakResetScheduler} runs nightly and zeroes streaks for
 *       users whose last action was &gt;2 days ago and who therefore can
 *       no longer be saved by grace.</li>
 * </ul>
 *
 * <p>Time is taken from an injected {@link Clock} so tests can pin "today"
 * without sleeping or stubbing static methods.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class StreakService {

    private final UserRepository userRepository;
    private final Clock clock;

    /**
     * Record a streak-qualifying action for the user and update their streak
     * accordingly. Safe to call multiple times per day — only the first call
     * each day mutates state. Errors are swallowed by callers (streak is a
     * nice-to-have, never a reason to fail the primary action).
     *
     * @return the user's streak length after this tick
     */
    @Transactional
    public int tick(UUID userId) {
        User user = userRepository.findById(userId).orElse(null);
        if (user == null) return 0;

        LocalDate today = LocalDate.now(clock);
        LocalDate last = user.getStreakLastActionDate();

        if (last != null && last.equals(today)) {
            // Already ticked today — idempotent no-op.
            return user.getStreakCount() == null ? 0 : user.getStreakCount();
        }

        int newCount;
        if (last == null) {
            // Brand-new streak.
            newCount = 1;
        } else if (last.equals(today.minusDays(1))) {
            // Normal consecutive-day increment.
            newCount = (user.getStreakCount() == null ? 0 : user.getStreakCount()) + 1;
        } else if (last.equals(today.minusDays(2)) && graceAvailable(user, today)) {
            // Single missed day — burn the weekly grace token to save the streak.
            user.setStreakGraceUsedAt(today.minusDays(1));
            newCount = (user.getStreakCount() == null ? 0 : user.getStreakCount()) + 1;
            log.debug("Streak grace consumed for user {} on {}", userId, today.minusDays(1));
        } else {
            // Too long since last action (or grace already spent this week): reset.
            newCount = 1;
        }

        user.setStreakCount(newCount);
        user.setStreakLastActionDate(today);
        userRepository.save(user);
        return newCount;
    }

    /**
     * Grace is available when the user has never used it, or when their last
     * grace day falls in a previous ISO week. One free skip per Monday-Sunday.
     */
    private boolean graceAvailable(User user, LocalDate today) {
        LocalDate graceUsedAt = user.getStreakGraceUsedAt();
        if (graceUsedAt == null) return true;
        LocalDate thisWeekMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        return graceUsedAt.isBefore(thisWeekMonday);
    }
}
