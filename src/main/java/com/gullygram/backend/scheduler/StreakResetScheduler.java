package com.gullygram.backend.scheduler;

import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/**
 * Nightly job that zeroes streaks for users whose last action is too old to
 * be saved even by the weekly grace day. Acts purely as a visual-correctness
 * sweeper — {@link com.gullygram.backend.service.StreakService#tick} handles
 * the "user came back just in time" case on its own.
 *
 * <p>Runs once a day at 03:00 server-time. Cron expression keeps it predictable
 * across restarts (a fixedDelay would drift relative to local midnight).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class StreakResetScheduler {

    private final UserRepository userRepository;
    private final Clock clock;

    @Scheduled(cron = "0 0 3 * * *")
    @Transactional
    public void resetExpiredStreaks() {
        LocalDate today = LocalDate.now(clock);
        // A streak is unrecoverable once last action is older than two days
        // (grace can save exactly one missed day, not two). today.minusDays(3)
        // is "more than 2 days ago": e.g. on Thursday, anything before Monday.
        LocalDate cutoff = today.minusDays(3);

        List<User> stale = userRepository.findUsersWithStreakLastActionBefore(cutoff);
        if (stale.isEmpty()) return;

        log.info("StreakResetScheduler: zeroing streak for {} user(s) inactive since {}",
                stale.size(), cutoff);
        for (User u : stale) {
            u.setStreakCount(0);
            // Leave streak_last_action_date alone so future ticks treat them
            // as a fresh start (the "elapsed > 2 days → reset to 1" branch).
        }
        userRepository.saveAll(stale);
    }
}
