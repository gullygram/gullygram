package com.gullygram.backend.config;

import com.gullygram.backend.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Collections;
import java.util.UUID;

@Configuration
@RequiredArgsConstructor
@Slf4j
public class JwtChannelInterceptor implements ChannelInterceptor {

    private final JwtUtil jwtUtil;
    private final com.gullygram.backend.repository.UserRepository userRepository;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);

        if (accessor != null && StompCommand.CONNECT.equals(accessor.getCommand())) {
            String authHeader = accessor.getFirstNativeHeader("Authorization");

            if (authHeader != null && authHeader.startsWith("Bearer ")) {
                String token = authHeader.substring(7);

                if (jwtUtil.validateToken(token)) {
                    UUID userId = jwtUtil.getUserIdFromToken(token);
                    
                    if (userRepository.existsById(userId)) {
                        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                                userId, null, Collections.emptyList()
                        );
                        
                        SecurityContextHolder.getContext().setAuthentication(authentication);
                        accessor.setUser(authentication);
                        log.info("WebSocket CONNECT authenticated for user: {}", userId);
                    } else {
                        log.warn("User {} from token does not exist", userId);
                        throw new org.springframework.messaging.MessagingException("User does not exist");
                    }
                } else {
                    log.warn("Invalid JWT token provided in WebSocket CONNECT");
                    throw new org.springframework.messaging.MessagingException("Invalid JWT token");
                }
            } else {
                log.warn("No Bearer token found in WebSocket CONNECT headers");
                throw new org.springframework.messaging.MessagingException("Missing Authorization header");
            }
        }
        return message;
    }
}
