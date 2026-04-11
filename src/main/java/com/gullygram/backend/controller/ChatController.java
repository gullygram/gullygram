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
        Object principal = authentication.getPrincipal();
        UUID senderId;
        if (principal instanceof UUID) {
            senderId = (UUID) principal;
        } else if (principal instanceof UserDetails) {
            senderId = UUID.fromString(((UserDetails) principal).getUsername());
        } else {
            log.error("Unknown principal type: {}", principal.getClass().getName());
            return;
        }
        log.info("WebSocket MESSAGE received - from: {} to: {}", senderId, request.getRecipientId());

        // 3. Save the message to the Postgres Database
        // savedMessage has isMine=true (computed from sender's perspective)
        MessageResponse savedMessage = messageService.sendMessage(senderId, request);

        // 4. Push to sender (isMine=true — correct)
        log.info("Broadcasting message {} to sender queue: /user/{}/queue/messages", savedMessage.getId(), senderId);
        messagingTemplate.convertAndSendToUser(
                senderId.toString(),
                "/queue/messages",
                savedMessage
        );

        // 5. Push to recipient with isMine=false so their bubble renders on the left
        MessageResponse recipientView = MessageResponse.builder()
                .id(savedMessage.getId())
                .conversationId(savedMessage.getConversationId())
                .senderId(savedMessage.getSenderId())
                .content(savedMessage.getContent())
                .isRead(false) // newly sent message is always unread for recipient
                .readAt(savedMessage.getReadAt())
                .createdAt(savedMessage.getCreatedAt())
                .isMine(false)
                .build();

        log.info("Broadcasting message {} to recipient queue: /user/{}/queue/messages", savedMessage.getId(), request.getRecipientId());
        messagingTemplate.convertAndSendToUser(
                request.getRecipientId().toString(),
                "/queue/messages",
                recipientView
        );
    }
}
