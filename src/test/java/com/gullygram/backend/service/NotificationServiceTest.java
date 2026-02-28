package com.gullygram.backend.service;

import com.gullygram.backend.entity.Notification;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.NotificationRepository;
import com.gullygram.backend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class NotificationServiceTest {

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PushNotificationService pushNotificationService;

    @InjectMocks
    private NotificationService notificationService;

    private UUID userId;
    private UUID actorId;

    @BeforeEach
    public void setup() {
        userId = UUID.randomUUID();
        actorId = UUID.randomUUID();
    }

    @Test
    public void testCreateNotification_TriggersPush() {
        // Arrange
        Notification.NotificationType type = Notification.NotificationType.NEW_MESSAGE;
        String message = "You have a new message";
        User user = User.builder().id(userId).build();
        User actor = User.builder().id(actorId).build();
        
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userRepository.findById(actorId)).thenReturn(Optional.of(actor));
        when(notificationRepository.save(any(Notification.class))).thenAnswer(i -> i.getArguments()[0]);

        // Act
        notificationService.createNotification(userId, type, actorId, "MESSAGE", UUID.randomUUID(), message);

        // Assert
        verify(notificationRepository, times(1)).save(any(Notification.class));
        verify(pushNotificationService, times(1)).sendPushToUser(
                eq(userId),
                eq("GullyGram"),
                eq(message),
                any()
        );
    }
}
