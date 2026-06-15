package com.gullygram.backend.service;

import com.gullygram.backend.entity.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * Routes member-facing pushes to the right recipient: a managed child (kid, no
 * app) has its notifications delivered to the parent who manages it; everyone
 * else gets their own. All kid-facing nudges (check-in, skill-up, renewal,
 * session reminders) go through here so parents — who hold the FCM token —
 * actually receive them.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class NudgeService {

    private final PushNotificationService pushNotificationService;

    /** Resolve the notifiable user for a member (parent if the member is a managed child). */
    public User recipientFor(User member) {
        return member != null && member.isManaged() ? member.getManagedBy() : member;
    }

    public void notifyMemberOrGuardian(User member, String title, String body, Map<String, String> data) {
        User recipient = recipientFor(member);
        if (recipient == null) return; // managed child not yet linked to a parent → nobody to notify
        try {
            pushNotificationService.sendPushToUser(recipient.getId(), title, body, data);
        } catch (Exception e) {
            log.warn("Nudge push failed for recipient {}: {}", recipient.getId(), e.getMessage());
        }
    }
}
