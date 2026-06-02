package com.gullygram.backend.scheduler;

import com.gullygram.backend.entity.HuddleSeries;
import com.gullygram.backend.repository.HuddleSeriesRepository;
import com.gullygram.backend.service.HuddleSeriesService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Nightly generator that keeps a rolling {@link HuddleSeriesService#WINDOW_DAYS}
 * window of concrete sessions materialised from every active recurring series.
 * Idempotent — {@code materialize} skips dates already created.
 *
 * Runs at 03:00 server-time (before the 04:00 subscription sweep).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class HuddleSeriesGeneratorScheduler {

    private final HuddleSeriesRepository seriesRepository;
    private final HuddleSeriesService huddleSeriesService;

    @Scheduled(cron = "0 0 3 * * *")
    public void generateUpcomingSessions() {
        List<HuddleSeries> active = seriesRepository.findByActiveTrue();
        if (active.isEmpty()) return;
        int total = 0;
        for (HuddleSeries series : active) {
            total += huddleSeriesService.materialize(series, HuddleSeriesService.WINDOW_DAYS);
        }
        log.info("HuddleSeriesGeneratorScheduler: generated {} session(s) from {} active series",
                total, active.size());
    }
}
