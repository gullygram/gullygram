package com.gullygram.backend.scheduler;

import com.gullygram.backend.entity.Huddle;
import com.gullygram.backend.entity.Notification;
import com.gullygram.backend.repository.HuddleRepository;
import com.gullygram.backend.service.PushNotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Fires the "remind your WhatsApp group" push to a Huddle's owner/host.
 *
 * <p>Runs every 5 minutes. Two paths depending on when the huddle starts:
 *
 * <ul>
 *   <li><b>Normal path (T-2h)</b> — huddle starts at or after {@value #EARLY_MORNING_CUTOFF_HOUR}:00
 *       local time. Fire when {@code startTime ∈ [now+115min, now+125min)}.</li>
 *   <li><b>Early-morning path (previous-evening fallback)</b> — huddle starts before
 *       {@value #EARLY_MORNING_CUTOFF_HOUR}:00 local. A T-2h push for a 6:30 AM huddle would
 *       wake the owner at 4:30 AM, which is exactly the wrong nudge for the most
 *       attendance-fragile sessions. Instead, fire on the evening of the day BEFORE the
 *       huddle at or after {@value #EVENING_REMINDER_HOUR}:00 local — owners are on their
 *       phones, have time to forward, and get a "set your alarm" mental cue.</li>
 * </ul>
 *
 * <p>Both paths share idempotency via {@code huddle.reminder_sent_at} — once stamped a
 * huddle never re-fires, even if the scheduler ticks 12 times within the eligibility
 * window.
 *
 * <p>The reminder is intentionally owner-only — group-wide WABA DMs are a paid follow-up.
 * The owner is the cheap, free transport: they tap, get pre-filled WhatsApp text, and
 * forward to their group.
 *
 * <p><b>TZ note:</b> all hour-of-day comparisons run against the JVM default TZ. Gullygram
 * is India-only; set {@code TZ=Asia/Kolkata} on the backend deploy so "hour < 8" means
 * "before 8 AM IST" and not "before 8 AM UTC" (which would be 1:30 PM IST and break
 * everything).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class HuddleReminderScheduler {

    private final HuddleRepository huddleRepository;
    private final PushNotificationService pushNotificationService;

    /** Reminder fires this many minutes before {@code startTime} on the normal path. */
    private static final long REMINDER_LEAD_MINUTES = 120;
    /**
     * Plus/minus slack on either side. Sized so consecutive scheduler ticks overlap
     * (no huddle falls in a gap); {@code reminder_sent_at} idempotency prevents
     * re-fires on the overlap. With a 15-min cadence, ±10 min gives a 20-min window
     * that comfortably covers each 15-min slice.
     */
    private static final long WINDOW_HALF_WIDTH_MINUTES = 10;

    /** Huddles starting strictly before this local hour use the previous-evening path. */
    private static final int EARLY_MORNING_CUTOFF_HOUR = 8;
    /** Earliest local hour the previous-evening fallback may fire on (owner is on their phone by 8 PM). */
    private static final int EVENING_REMINDER_HOUR = 20;

    // Cadence is 15 min (not 5) so Neon Postgres can scale to zero between ticks —
    // ~67% reduction in DB compute cost. The wider window above ensures no huddle
    // is missed by the longer interval.
    @Scheduled(fixedDelay = 15 * 60 * 1000)
    @Transactional
    public void sendReminders() {
        LocalDateTime now = LocalDateTime.now();

        // De-dupe in case the same huddle matches both queries (shouldn't, but cheap to be safe).
        Map<UUID, Huddle> dueById = new LinkedHashMap<>();

        // --- Normal path: T-2h window, but only for huddles starting at >= 8 AM local.
        LocalDateTime from = now.plusMinutes(REMINDER_LEAD_MINUTES - WINDOW_HALF_WIDTH_MINUTES);
        LocalDateTime to = now.plusMinutes(REMINDER_LEAD_MINUTES + WINDOW_HALF_WIDTH_MINUTES);
        for (Huddle h : huddleRepository.findHuddlesForReminder(from, to)) {
            if (h.getStartTime() != null && h.getStartTime().getHour() >= EARLY_MORNING_CUTOFF_HOUR) {
                dueById.put(h.getId(), h);
            }
        }

        // --- Early-morning path: huddle is tomorrow's pre-8-AM, NOW is in the evening of the day before.
        if (now.getHour() >= EVENING_REMINDER_HOUR) {
            LocalDate tomorrow = now.toLocalDate().plusDays(1);
            LocalDateTime tomorrowStart = tomorrow.atStartOfDay();
            LocalDateTime tomorrowCutoff = tomorrow.atTime(EARLY_MORNING_CUTOFF_HOUR, 0);
            for (Huddle h : huddleRepository.findHuddlesForReminder(tomorrowStart, tomorrowCutoff)) {
                dueById.put(h.getId(), h);
            }
        }

        if (dueById.isEmpty()) return;

        List<Huddle> due = new ArrayList<>(dueById.values());
        log.info("HuddleReminderScheduler: firing reminders for {} huddle(s)", due.size());

        for (Huddle h : due) {
            try {
                UUID ownerUserId = resolveOwner(h);
                if (ownerUserId == null) {
                    log.debug("Huddle {} has no resolvable owner; skipping reminder", h.getId());
                } else {
                    boolean isEarlyMorning = h.getStartTime() != null
                            && h.getStartTime().getHour() < EARLY_MORNING_CUTOFF_HOUR;
                    String title;
                    String body;
                    if (isEarlyMorning) {
                        title = "Tomorrow morning: " + h.getTitle();
                        body = "Forward the morning reminder to your WhatsApp group tonight.";
                    } else {
                        title = "Remind your group?";
                        body = h.getTitle() + " starts in 2h. Tap to forward a WhatsApp reminder.";
                    }

                    Map<String, String> data = new HashMap<>();
                    data.put("type", Notification.NotificationType.HUDDLE_REMINDER_OWNER.name());
                    data.put("huddleId", h.getId().toString());
                    data.put("deeplink", "/huddles/" + h.getId() + "?remind=1");

                    pushNotificationService.sendPushToUser(ownerUserId, title, body, data);
                }
            } catch (Exception e) {
                log.warn("Failed to send reminder for huddle {}: {}", h.getId(), e.getMessage());
            } finally {
                // Always stamp so a transient failure doesn't cause re-fires every 5 minutes.
                h.setReminderSentAt(LocalDateTime.now());
            }
        }
        huddleRepository.saveAll(due);
    }

    /** Prefer the operational host when set; otherwise fall back to the creator. */
    private UUID resolveOwner(Huddle h) {
        if (h.getHost() != null && h.getHost().getId() != null) return h.getHost().getId();
        if (h.getCreator() != null && h.getCreator().getId() != null) return h.getCreator().getId();
        return null;
    }
}
