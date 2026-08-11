package com.gullygram.backend.service;

import com.gullygram.backend.entity.Notification;
import com.gullygram.backend.entity.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Routes member-facing nudges to the right recipient: a managed child (kid, no
 * app) has its notifications delivered to the parent who manages it; everyone
 * else gets their own. Each nudge lands in TWO places — a push (for parents who
 * hold an FCM token) AND an in-app Alerts entry (visible even without a token,
 * e.g. on web). All kid-facing nudges (check-in, skill-up, renewal, session
 * reminders) go through here.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class NudgeService {

    private final PushNotificationService pushNotificationService;
    private final NotificationService notificationService;

    /** Resolve the notifiable user for a member (parent if the member is a managed child). */
    public User recipientFor(User member) {
        return member != null && member.isManaged() ? member.getManagedBy() : member;
    }

    /**
     * Notify the member (or their guardian) both in-app and via push.
     *
     * @param type       the in-app notification type (drives the Alerts icon/route)
     * @param title      push title (the rich one — "✅ Checked in")
     * @param body       message shown in both the push and the Alerts list
     * @param entityType optional deep-link entity type (e.g. "huddle"), may be null
     * @param entityId   optional deep-link entity id, may be null
     */
    public void notifyMemberOrGuardian(User member, Notification.NotificationType type,
                                       String title, String body, String entityType, UUID entityId) {
        User recipient = recipientFor(member);
        if (recipient == null) return; // managed child not yet linked to a parent → nobody to notify

        // In-app Alerts entry (no push here — we send a richer-titled one below).
        try {
            notificationService.createInApp(recipient.getId(), type, null, entityType, entityId, body);
        } catch (Exception e) {
            log.warn("In-app nudge failed for recipient {}: {}", recipient.getId(), e.getMessage());
        }

        // Push (no-op when the recipient has no FCM token).
        Map<String, String> data = new HashMap<>();
        data.put("type", type.name());
        if (entityType != null) data.put("entityType", entityType);
        if (entityId != null) data.put("entityId", entityId.toString());
        try {
            pushNotificationService.sendPushToUser(recipient.getId(), title, body, data);
        } catch (Exception e) {
            log.warn("Nudge push failed for recipient {}: {}", recipient.getId(), e.getMessage());
        }
    }
}
