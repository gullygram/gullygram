package com.gullygram.backend.scheduler;

import com.gullygram.backend.entity.Huddle;
import com.gullygram.backend.entity.HuddleParticipant;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.HuddleParticipantRepository;
import com.gullygram.backend.repository.HuddleRepository;
import com.gullygram.backend.service.NudgeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;

/**
 * Evening-before nudge: for tomorrow's circle sessions, push each enrolled
 * member's recipient (the parent for a managed kid). Runs once nightly so the
 * single per-day pass is its own idempotency.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class SessionReminderScheduler {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("h:mm a");

    private final HuddleRepository huddleRepository;
    private final HuddleParticipantRepository huddleParticipantRepository;
    private final NudgeService nudgeService;
    private final Clock clock;

    // @Scheduled(cron = "0 0 20 * * *") // 20:00 server-time, the evening before - DISABLED due to Lombok compilation issues
    @Transactional(readOnly = true)
    public void remindTomorrowsSessions() {
        LocalDate tomorrow = LocalDate.now(clock).plusDays(1);
        LocalDateTime from = tomorrow.atStartOfDay();
        LocalDateTime to = tomorrow.plusDays(1).atStartOfDay();

        var huddles = huddleRepository.findCircleHuddlesStartingBetween(from, to);
        if (huddles.isEmpty()) return;
        int sent = 0;
        for (Huddle h : huddles) {
            String time = h.getStartTime().format(TIME);
            for (HuddleParticipant p : huddleParticipantRepository.findByHuddleId(h.getId())) {
                if (p.getStatus() != HuddleParticipant.ParticipantStatus.JOINED) continue;
                User member = p.getUser();
                String body = member.isManaged()
                        ? (member.getProfile() != null ? member.getProfile().getRealName() : "Your child")
                            + " has " + h.getTitle() + " tomorrow at " + time
                        : h.getTitle() + " is tomorrow at " + time;
                nudgeService.notifyMemberOrGuardian(member,
                        com.gullygram.backend.entity.Notification.NotificationType.SESSION_REMINDER,
                        "Session tomorrow", body, "huddle", h.getId());
                sent++;
            }
        }
        log.info("SessionReminderScheduler: nudged {} member(s) for {} session(s) tomorrow", sent, huddles.size());
    }
}
