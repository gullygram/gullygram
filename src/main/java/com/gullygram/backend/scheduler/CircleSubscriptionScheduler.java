package com.gullygram.backend.scheduler;

import com.gullygram.backend.entity.CircleMember;
import com.gullygram.backend.entity.CircleMember.SubscriptionStatus;
import com.gullygram.backend.repository.CircleMemberRepository;
import com.gullygram.backend.service.PushNotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Nightly maintenance for paid-circle subscriptions:
 *
 * <ul>
 *   <li><b>Expiry sweep</b> — flips ACTIVE members past their 30-day window to
 *       EXPIRED so the access gates close.</li>
 *   <li><b>Renewal reminder</b> — pushes ACTIVE members whose membership lapses
 *       within the next 5 days, nudging them to renew before they lose access.</li>
 * </ul>
 *
 * Runs at 04:00 server-time — after the 03:00 streak job, before morning use.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class CircleSubscriptionScheduler {

    private final CircleMemberRepository circleMemberRepository;
    private final PushNotificationService pushNotificationService;
    private final Clock clock;

    @Scheduled(cron = "0 0 4 * * *")
    @Transactional
    public void sweepSubscriptions() {
        LocalDateTime now = LocalDateTime.now(clock);
        expireLapsedMemberships(now);
        sendRenewalReminders(now);
    }

    private void expireLapsedMemberships(LocalDateTime now) {
        List<CircleMember> lapsed = circleMemberRepository
                .findBySubscriptionStatusAndSubscriptionExpiresAtBefore(SubscriptionStatus.ACTIVE, now);
        if (lapsed.isEmpty()) return;

        log.info("CircleSubscriptionScheduler: expiring {} lapsed membership(s)", lapsed.size());
        for (CircleMember m : lapsed) {
            m.setSubscriptionStatus(SubscriptionStatus.EXPIRED);
            pushNotificationService.sendPushToUser(m.getUser().getId(),
                    "Membership expired",
                    "Your " + m.getCircle().getName() + " membership ended. Renew ₹"
                            + m.getCircle().getPricePerMonth().intValue() + " to keep your spot.",
                    Map.of("type", "CIRCLE_SUBSCRIPTION_EXPIRED",
                            "circleId", m.getCircle().getId().toString()));
        }
        circleMemberRepository.saveAll(lapsed);
    }

    private void sendRenewalReminders(LocalDateTime now) {
        // Window: expiring in the next 5 days. The job runs daily, so a member
        // gets a nudge on each of their final 5 days — acceptable for v1.
        List<CircleMember> expiringSoon = circleMemberRepository
                .findBySubscriptionStatusAndSubscriptionExpiresAtBetween(
                        SubscriptionStatus.ACTIVE, now, now.plusDays(5));
        if (expiringSoon.isEmpty()) return;

        log.info("CircleSubscriptionScheduler: {} membership(s) up for renewal reminder", expiringSoon.size());
        for (CircleMember m : expiringSoon) {
            pushNotificationService.sendPushToUser(m.getUser().getId(),
                    "Renew " + m.getCircle().getName() + "?",
                    "Your membership ends soon. Renew ₹"
                            + m.getCircle().getPricePerMonth().intValue() + " to stay in.",
                    Map.of("type", "CIRCLE_SUBSCRIPTION_RENEWAL",
                            "circleId", m.getCircle().getId().toString()));
        }
    }
}
