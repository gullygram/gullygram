package com.gullygram.backend.scheduler;

import com.gullygram.backend.entity.Huddle;
import com.gullygram.backend.repository.HuddleRepository;
import com.gullygram.backend.service.HuddleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Periodically closes Huddles whose endTime has passed and are still OPEN.
 * Runs every 5 minutes. If the backend is down during expiry, it will
 * auto-close on the next startup cycle.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class HuddleExpiryScheduler {

    private final HuddleRepository huddleRepository;
    private final HuddleService huddleService;

    // Runs every 30 min. Expiry is forgiving — a closed huddle being marked
    // COMPLETED up to 30 min late has no user-visible impact. The longer cadence
    // lets Neon Postgres scale to zero between ticks (~67% DB cost reduction).
    @Scheduled(fixedDelay = 30 * 60 * 1000)
    @Transactional
    public void closeExpiredHuddles() {
        List<Huddle> expired = huddleRepository.findExpiredHuddles(LocalDateTime.now());
        if (expired.isEmpty()) return;

        log.info("HuddleExpiryScheduler: closing {} expired huddle(s)", expired.size());
        for (Huddle huddle : expired) {
            huddle.setStatus(Huddle.HuddleStatus.COMPLETED);
            log.debug("  → Auto-closed huddle '{}' (id={})", huddle.getTitle(), huddle.getId());
        }
        huddleRepository.saveAll(expired);

        // Send after-action report notifications for each huddle just closed
        for (Huddle huddle : expired) {
            try {
                huddleService.notifyHuddleCompleted(huddle);
            } catch (Exception e) {
                log.warn("Failed to notify completion for huddle {}: {}", huddle.getId(), e.getMessage());
            }
        }
    }
}
