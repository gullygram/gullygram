package com.gullygram.backend.service;

import com.google.firebase.messaging.*;
import com.gullygram.backend.entity.FcmToken;
import com.gullygram.backend.repository.FcmTokenRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class PushNotificationService {

    private final FcmTokenRepository fcmTokenRepository;

    /**
     * Send a notification to all devices registered to a specific user
     */
    public void sendPushToUser(UUID userId, String title, String body, Map<String, String> data) {
        List<FcmToken> tokens = fcmTokenRepository.findByUserId(userId);
        if (tokens.isEmpty()) {
            log.debug("No FCM tokens found for user {}, skipping push notification", userId);
            return;
        }

        List<String> registrationTokens = tokens.stream()
                .map(FcmToken::getToken)
                .collect(Collectors.toList());

        MulticastMessage message = MulticastMessage.builder()
                .setNotification(Notification.builder()
                        .setTitle(title)
                        .setBody(body)
                        .build())
                .putAllData(data)
                .addAllTokens(registrationTokens)
                .build();

        try {
            BatchResponse response = FirebaseMessaging.getInstance().sendEachForMulticast(message);
            log.info("Successfully sent {} push notifications to user {}. Success count: {}, Failure count: {}", 
                    registrationTokens.size(), userId, response.getSuccessCount(), response.getFailureCount());
            
            if (response.getFailureCount() > 0) {
                // Handle invalid tokens (e.g., app uninstalled)
                for (int i = 0; i < response.getResponses().size(); i++) {
                    if (!response.getResponses().get(i).isSuccessful()) {
                        String invalidToken = registrationTokens.get(i);
                        log.warn("Failed to send push to token: {}. Error: {}", 
                                invalidToken, response.getResponses().get(i).getException().getMessage());
                        // Optional: clean up invalid tokens from DB
                        // fcmTokenRepository.deleteByToken(invalidToken);
                    }
                }
            }
        } catch (FirebaseMessagingException e) {
            log.error("Error sending multicast push to user {}", userId, e);
        }
    }
}
