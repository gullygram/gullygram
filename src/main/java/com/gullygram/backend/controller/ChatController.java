package com.gullygram.backend.controller;

import com.gullygram.backend.dto.request.SendMessageRequest;
import com.gullygram.backend.dto.response.MessageResponse;
import com.gullygram.backend.service.MessageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;

import java.util.UUID;

@Controller
@RequiredArgsConstructor
@Slf4j
public class ChatController {

    private final MessageService messageService;
    private final SimpMessagingTemplate messagingTemplate;

    /**
     * Handles incoming WebSocket messages sent to /app/chat.send
     * Example: Frontend sends to destination "/app/chat.send"
     */
    @MessageMapping("/chat.send")
    public void processMessage(@Payload SendMessageRequest request, SimpMessageHeaderAccessor headerAccessor) {
        
        // 1. Extract the authenticated user from the WebSocket session (Set by JwtChannelInterceptor)
        Authentication authentication = (Authentication) headerAccessor.getUser();
        if (authentication == null || !authentication.isAuthenticated()) {
            log.error("Unauthorized STOMP message received for recipient {}", request.getRecipientId());
            return;
        }

        // 2. Determine the Sender's UUID
        UserDetails userDetails = (UserDetails) authentication.getPrincipal();
        UUID senderId = UUID.fromString(userDetails.getUsername());
        log.info("WebSocket MESSAGE received - from: {} to: {}", senderId, request.getRecipientId());

        // 3. Save the message to the Postgres Database
        MessageResponse savedMessage = messageService.sendMessage(senderId, request);

        // 4. Broadcast the saved message to both the Sender and Recipient's personal WebSocket queues
        // The sender receives it back so their UI knows the server successfully processed and timestamped it
        messagingTemplate.convertAndSendToUser(
                senderId.toString(),
                "/queue/messages",
                savedMessage
        );

        // The recipient receives it so their UI can show the new message bubble instantly
        messagingTemplate.convertAndSendToUser(
                request.getRecipientId().toString(),
                "/queue/messages",
                savedMessage
        );
    }
}
