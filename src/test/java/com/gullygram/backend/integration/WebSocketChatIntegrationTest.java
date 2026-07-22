package com.gullygram.backend.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gullygram.backend.dto.request.SendMessageRequest;
import com.gullygram.backend.dto.response.MessageResponse;
import com.gullygram.backend.entity.Relationship;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.RelationshipRepository;
import com.gullygram.backend.repository.UserRepository;
import com.gullygram.backend.security.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;
import org.springframework.web.socket.sockjs.client.SockJsClient;
import org.springframework.web.socket.sockjs.client.Transport;
import org.springframework.web.socket.sockjs.client.WebSocketTransport;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public class WebSocketChatIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RelationshipRepository relationshipRepository;

    @Autowired
    private org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    private String wsUrl;
    private WebSocketStompClient stompClient;
    private User userA;
    private User userB;

    @BeforeEach
    public void setup() {
        wsUrl = "ws://localhost:" + port + "/ws";
        
        // Setup STOMP Client with SockJS and JSR310 support
        List<Transport> transports = new ArrayList<>();
        transports.add(new WebSocketTransport(new StandardWebSocketClient()));
        stompClient = new WebSocketStompClient(new SockJsClient(transports));
        
        // Ensure LocalDateTime support
        MappingJackson2MessageConverter converter = new MappingJackson2MessageConverter();
        converter.setObjectMapper(objectMapper); // Use the autowired ObjectMapper which has JSR310 registered
        stompClient.setMessageConverter(converter);

        // Clean ALL FK-dependent tables in correct order
        jdbcTemplate.execute("DELETE FROM vibe_checks");
        jdbcTemplate.execute("DELETE FROM message");
        jdbcTemplate.execute("DELETE FROM conversation");
        jdbcTemplate.execute("DELETE FROM notification");
        jdbcTemplate.execute("DELETE FROM relationship");
        jdbcTemplate.execute("DELETE FROM post_interest_tag");
        jdbcTemplate.execute("DELETE FROM post_like");
        jdbcTemplate.execute("DELETE FROM post");
        jdbcTemplate.execute("DELETE FROM fcm_token");
        jdbcTemplate.execute("DELETE FROM user_profile");
        jdbcTemplate.execute("DELETE FROM users");

        userA = userRepository.save(User.builder().email("userA@test.com").passwordHash("hash").status(User.UserStatus.ACTIVE).build());
        userB = userRepository.save(User.builder().email("userB@test.com").passwordHash("hash").status(User.UserStatus.ACTIVE).build());

        relationshipRepository.save(Relationship.builder()
                .requester(userA).receiver(userB)
                .status(Relationship.RelationshipStatus.ACCEPTED).build());
    }

    @Test
    public void testSendAndReceiveMessage() throws Exception {
        String tokenA = jwtUtil.generateToken(userA.getId(), userA.getRole());
        String tokenB = jwtUtil.generateToken(userB.getId(), userB.getRole());

        BlockingQueue<MessageResponse> blockingQueue = new LinkedBlockingDeque<>();

        // Client B Subscribes
        StompHeaders connectHeadersB = new StompHeaders();
        connectHeadersB.add("Authorization", "Bearer " + tokenB);
        
        StompSession sessionB = stompClient.connect(wsUrl, new WebSocketHttpHeaders(), connectHeadersB, new StompSessionHandlerAdapter() {
            @Override
            public void handleException(StompSession session, StompCommand command, StompHeaders headers, byte[] payload, Throwable exception) {
                System.err.println("Client B Exception: " + exception.getMessage());
            }
            @Override
            public void handleTransportError(StompSession session, Throwable exception) {
                System.err.println("Client B Transport Error: " + exception.getMessage());
            }
        }).get(10, TimeUnit.SECONDS);
        
        System.out.println("Client B connected. Session ID: " + sessionB.getSessionId());

        sessionB.subscribe("/user/queue/messages", new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return MessageResponse.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                System.out.println("Client B received frame: " + payload);
                blockingQueue.add((MessageResponse) payload);
            }
        });

        // Client A Connects and Sends
        StompHeaders connectHeadersA = new StompHeaders();
        connectHeadersA.add("Authorization", "Bearer " + tokenA);
        
        StompSession sessionA = stompClient.connect(wsUrl, new WebSocketHttpHeaders(), connectHeadersA, new StompSessionHandlerAdapter() {
            @Override
            public void handleException(StompSession session, StompCommand command, StompHeaders headers, byte[] payload, Throwable exception) {
                System.err.println("Client A Exception: " + exception.getMessage());
            }
        }).get(10, TimeUnit.SECONDS);

        System.out.println("Client A connected. Session ID: " + sessionA.getSessionId());

        SendMessageRequest request = new SendMessageRequest();
        request.setRecipientId(userB.getId());
        request.setContent("Hello WebSocket!");

        sessionA.send("/app/chat.send", request);

        // Assert Message Received by B
        MessageResponse received = blockingQueue.poll(20, TimeUnit.SECONDS);
        assertNotNull(received, "Message should be received by Client B");
        assertEquals("Hello WebSocket!", received.getContent());
        assertEquals(userA.getId(), received.getSenderId());
    }

    @Test
    public void testConnect_InvalidToken() {
        String invalidToken = "Bearer invalid.token.here";

        StompHeaders connectHeaders = new StompHeaders();
        connectHeaders.add("Authorization", invalidToken);

        // We expect an Exception (likely ExecutionException wrapping a ConnectionLostException)
        assertThrows(Exception.class, () -> {
            stompClient.connect(wsUrl, new WebSocketHttpHeaders(), connectHeaders, new StompSessionHandlerAdapter() {}).get(5, TimeUnit.SECONDS);
        });
    }
}
