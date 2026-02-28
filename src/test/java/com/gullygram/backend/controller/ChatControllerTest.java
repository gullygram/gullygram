package com.gullygram.backend.controller;

import com.gullygram.backend.dto.request.SendMessageRequest;
import com.gullygram.backend.dto.response.MessageResponse;
import com.gullygram.backend.service.MessageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collections;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class ChatControllerTest {

    @Mock
    private MessageService messageService;

    @Mock
    private SimpMessagingTemplate messagingTemplate;

    @InjectMocks
    private ChatController chatController;

    private UUID senderId;
    private UUID recipientId;
    private SendMessageRequest request;
    private MessageResponse mockResponse;
    private SimpMessageHeaderAccessor headerAccessor;

    @BeforeEach
    public void setup() {
        senderId = UUID.randomUUID();
        recipientId = UUID.randomUUID();

        request = new SendMessageRequest();
        request.setRecipientId(recipientId);
        request.setContent("Secure Payload");

        mockResponse = MessageResponse.builder()
                .id(UUID.randomUUID())
                .senderId(senderId)
                .content(request.getContent())
                .build();

        headerAccessor = SimpMessageHeaderAccessor.create();
    }

    @Test
    public void testProcessMessage_Success() {
        // Mock authentication
        UserDetails userDetails = new User(senderId.toString(), "dummy", Collections.emptyList());
        Authentication auth = new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
        headerAccessor.setUser(auth);

        when(messageService.sendMessage(senderId, request)).thenReturn(mockResponse);

        // Execute controller method
        chatController.processMessage(request, headerAccessor);

        // Verify message is saved
        verify(messageService, times(1)).sendMessage(senderId, request);

        // Verify message is routed to BOTH sender and recipient personal queues via STOMP
        verify(messagingTemplate, times(1)).convertAndSendToUser(
                eq(senderId.toString()),
                eq("/queue/messages"),
                eq(mockResponse)
        );

        verify(messagingTemplate, times(1)).convertAndSendToUser(
                eq(recipientId.toString()),
                eq("/queue/messages"),
                eq(mockResponse)
        );
    }

    @Test
    public void testProcessMessage_Unauthenticated_ShouldAbort() {
        // No user set on headerAccessor

        chatController.processMessage(request, headerAccessor);

        // Verify nothing happened
        verify(messageService, never()).sendMessage(any(), any());
        verify(messagingTemplate, never()).convertAndSendToUser(anyString(), anyString(), any());
    }
}
