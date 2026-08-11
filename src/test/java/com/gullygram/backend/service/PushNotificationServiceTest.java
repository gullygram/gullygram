package com.gullygram.backend.service;

import com.google.firebase.messaging.*;
import com.gullygram.backend.entity.FcmToken;
import com.gullygram.backend.repository.FcmTokenRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class PushNotificationServiceTest {

    @Mock
    private FcmTokenRepository fcmTokenRepository;

    @Mock
    private FirebaseMessaging firebaseMessaging;

    @Mock
    private BatchResponse batchResponse;

    @InjectMocks
    private PushNotificationService pushNotificationService;

    private MockedStatic<FirebaseMessaging> mockedFirebaseMessaging;
    private UUID userId;
    private String token1 = "token1";
    private String token2 = "token2";

    @BeforeEach
    public void setup() {
        userId = UUID.randomUUID();
        mockedFirebaseMessaging = mockStatic(FirebaseMessaging.class);
        mockedFirebaseMessaging.when(FirebaseMessaging::getInstance).thenReturn(firebaseMessaging);
    }

    @AfterEach
    public void tearDown() {
        mockedFirebaseMessaging.close();
    }

    @Test
    public void testSendPushToUser_Success() throws FirebaseMessagingException {
        // Arrange
        FcmToken fcmToken1 = FcmToken.builder().token(token1).build();
        FcmToken fcmToken2 = FcmToken.builder().token(token2).build();
        when(fcmTokenRepository.findByUserId(userId)).thenReturn(List.of(fcmToken1, fcmToken2));
        
        when(firebaseMessaging.sendEachForMulticast(any(MulticastMessage.class))).thenReturn(batchResponse);
        when(batchResponse.getSuccessCount()).thenReturn(2);
        when(batchResponse.getFailureCount()).thenReturn(0);

        // Act
        pushNotificationService.sendPushToUser(userId, "Title", "Body", Map.of("key", "value"));

        // Assert
        verify(firebaseMessaging, times(1)).sendEachForMulticast(any(MulticastMessage.class));
        verify(fcmTokenRepository, times(1)).findByUserId(userId);
    }

    @Test
    public void testSendPushToUser_NoTokens() throws FirebaseMessagingException {
        // Arrange
        when(fcmTokenRepository.findByUserId(userId)).thenReturn(List.of());

        // Act
        pushNotificationService.sendPushToUser(userId, "Title", "Body", Map.of());

        // Assert
        verify(firebaseMessaging, never()).sendEachForMulticast(any());
        verify(fcmTokenRepository, times(1)).findByUserId(userId);
    }

    @Test
    public void testSendPushToUser_PartialFailure() throws FirebaseMessagingException {
        // Arrange
        FcmToken fcmToken1 = FcmToken.builder().token(token1).build();
        when(fcmTokenRepository.findByUserId(userId)).thenReturn(List.of(fcmToken1));
        
        when(firebaseMessaging.sendEachForMulticast(any(MulticastMessage.class))).thenReturn(batchResponse);
        when(batchResponse.getSuccessCount()).thenReturn(0);
        when(batchResponse.getFailureCount()).thenReturn(1);
        
        SendResponse sendResponse = mock(SendResponse.class);
        when(sendResponse.isSuccessful()).thenReturn(false);
        when(sendResponse.getException()).thenReturn(mock(FirebaseMessagingException.class));
        when(batchResponse.getResponses()).thenReturn(List.of(sendResponse));

        // Act
        pushNotificationService.sendPushToUser(userId, "Title", "Body", Map.of());

        // Assert
        verify(firebaseMessaging, times(1)).sendEachForMulticast(any());
    }
}
