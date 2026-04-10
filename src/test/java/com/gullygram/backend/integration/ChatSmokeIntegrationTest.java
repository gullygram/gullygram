package com.gullygram.backend.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gullygram.backend.dto.request.SendMessageRequest;
import com.gullygram.backend.entity.Relationship;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.entity.UserProfile;
import com.gullygram.backend.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Chat Smoke Integration Tests
 *
 * Covers the bugs fixed in the alignment/timestamp sprint:
 *   1. isMine flag — sender sees true, receiver sees false on the SAME message
 *   2. Message ordering — API must return messages DESC (newest first)
 *   3. Heartbeat — POST /me/heartbeat updates lastActiveAt
 *   4. Mark-as-read — unread count drops to 0 and readAt is stamped
 *   5. Edge cases — 403 for non-participants, 4xx for self-message
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class ChatSmokeIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;

    @Autowired private UserRepository            userRepository;
    @Autowired private UserProfileRepository     userProfileRepository;
    @Autowired private RelationshipRepository    relationshipRepository;
    @Autowired private PostRepository            postRepository;
    @Autowired private NotificationRepository    notificationRepository;
    @Autowired private HuddleParticipantRepository huddleParticipantRepository;
    @Autowired private HuddleRepository          huddleRepository;
    @Autowired private CircleMemberRepository    circleMemberRepository;
    @Autowired private CircleRepository          circleRepository;

    private User alice;
    private User bob;
    private User charlie;

    // ── Setup ─────────────────────────────────────────────────────────────────

    @BeforeEach
    void setup() {
        jdbcTemplate.execute("DELETE FROM vibe_checks");
        jdbcTemplate.execute("DELETE FROM message");
        jdbcTemplate.execute("DELETE FROM conversation");
        notificationRepository.deleteAll();
        huddleParticipantRepository.deleteAll();
        huddleRepository.deleteAll();
        circleMemberRepository.deleteAll();
        circleRepository.deleteAll();
        relationshipRepository.deleteAll();
        postRepository.deleteAll();
        userRepository.deleteAll();

        alice   = userRepository.save(User.builder().email("alice@smoke.com").passwordHash("h").phone("1000000001").status(User.UserStatus.ACTIVE).build());
        bob     = userRepository.save(User.builder().email("bob@smoke.com").passwordHash("h").phone("1000000002").status(User.UserStatus.ACTIVE).build());
        charlie = userRepository.save(User.builder().email("charlie@smoke.com").passwordHash("h").phone("1000000003").status(User.UserStatus.ACTIVE).build());

        // @MapsId derives userId from the user association — do not set userId explicitly
        userProfileRepository.save(UserProfile.builder().user(alice).alias("Alice").build());
        userProfileRepository.save(UserProfile.builder().user(bob).alias("Bob").build());
        userProfileRepository.save(UserProfile.builder().user(charlie).alias("Charlie").build());

        // Alice ↔ Bob are friends
        relationshipRepository.save(Relationship.builder()
                .requester(alice).receiver(bob)
                .status(Relationship.RelationshipStatus.ACCEPTED).build());
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    /** Build a Spring Security Authentication token for a given user. */
    private Authentication authFor(User user) {
        return new UsernamePasswordAuthenticationToken(user.getId(), null, Collections.emptyList());
    }

    /** Perform a request with the given user's auth context attached inline. */
    private MvcResult perform(MockHttpServletRequestBuilder req, User user) throws Exception {
        return mockMvc.perform(req.with(authentication(authFor(user)))).andReturn();
    }

    private MvcResult sendMsg(User from, User to, String content) throws Exception {
        SendMessageRequest body = new SendMessageRequest();
        body.setRecipientId(to.getId());
        body.setContent(content);
        return perform(
                post("/api/messages/send")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)),
                from);
    }

    private String getConvId(User viewer) throws Exception {
        String json = perform(get("/api/messages/conversations"), viewer).getResponse().getContentAsString();
        return objectMapper.readTree(json).path("data").get(0).path("id").asText();
    }

    private String getConvDetail(User viewer, String convId) throws Exception {
        return perform(get("/api/messages/conversations/" + convId), viewer)
                .getResponse().getContentAsString();
    }

    // ── 1. isMine flag ────────────────────────────────────────────────────────

    @Nested
    @DisplayName("isMine flag — bubble direction")
    class IsMineFlag {

        @Test
        @DisplayName("Alice's own message → isMine=true when she fetches the conversation")
        void aliceOwnMessage_isMineTrue() throws Exception {
            sendMsg(alice, bob, "Hello Bob");
            String convId = getConvId(alice);

            mockMvc.perform(get("/api/messages/conversations/" + convId)
                            .with(authentication(authFor(alice))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.messages[*].isMine", everyItem(is(true))));
        }

        @Test
        @DisplayName("Bob's reply → isMine=false when Alice fetches the conversation")
        void bobReply_isMineFalseForAlice() throws Exception {
            sendMsg(alice, bob, "Hi Bob");
            String convId = getConvId(alice);
            sendMsg(bob, alice, "Hey Alice");

            mockMvc.perform(get("/api/messages/conversations/" + convId)
                            .with(authentication(authFor(alice))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath(
                            "$.data.messages[?(@.senderId=='" + bob.getId() + "')].isMine",
                            everyItem(is(false))
                    ));
        }

        @Test
        @DisplayName("Same message: isMine=true for Alice (sender), isMine=false for Bob (recipient)")
        void sameMessage_isMineSymmetric() throws Exception {
            sendMsg(alice, bob, "Symmetry check");

            // Alice's view of her own message
            String convId = getConvId(alice);
            String aliceBody = getConvDetail(alice, convId);
            boolean aliceIsMine = objectMapper.readTree(aliceBody)
                    .path("data").path("messages").get(0).path("isMine").asBoolean();
            assertTrue(aliceIsMine, "Sender (Alice) should see isMine=true");

            // Bob's view of the same message
            String bobConvId = getConvId(bob);
            String bobBody = getConvDetail(bob, bobConvId);
            boolean bobIsMine = objectMapper.readTree(bobBody)
                    .path("data").path("messages").get(0).path("isMine").asBoolean();
            assertFalse(bobIsMine, "Recipient (Bob) should see isMine=false for Alice's message");
        }

        @Test
        @DisplayName("Mixed conversation — each message has correct isMine per sender")
        void mixedConversation_isMinePerSender() throws Exception {
            sendMsg(alice, bob, "Msg 1 from Alice");
            sendMsg(bob,   alice, "Msg 2 from Bob");
            sendMsg(alice, bob, "Msg 3 from Alice");

            String convId   = getConvId(alice);
            String body     = getConvDetail(alice, convId);
            var messages    = objectMapper.readTree(body).path("data").path("messages");

            for (var msg : messages) {
                boolean senderIsAlice = msg.path("senderId").asText().equals(alice.getId().toString());
                boolean isMine        = msg.path("isMine").asBoolean();
                assertEquals(senderIsAlice, isMine,
                        "senderId=" + msg.path("senderId").asText()
                        + " expected isMine=" + senderIsAlice + " got " + isMine);
            }
        }
    }

    // ── 2. Message ordering ───────────────────────────────────────────────────

    @Nested
    @DisplayName("Message ordering — API returns DESC")
    class MessageOrdering {

        @Test
        @DisplayName("Messages are returned newest-first (DESC by createdAt)")
        void messages_returnedDescByCreatedAt() throws Exception {
            sendMsg(alice, bob, "First");
            sendMsg(alice, bob, "Second");
            sendMsg(alice, bob, "Third");

            String convId = getConvId(alice);
            String body   = getConvDetail(alice, convId);
            var messages  = objectMapper.readTree(body).path("data").path("messages");

            assertTrue(messages.size() >= 3);
            for (int i = 0; i < messages.size() - 1; i++) {
                String t1 = messages.get(i).path("createdAt").asText();
                String t2 = messages.get(i + 1).path("createdAt").asText();
                assertTrue(t1.compareTo(t2) >= 0,
                        "messages[" + i + "] (" + t1 + ") should be >= messages[" + (i+1) + "] (" + t2 + ")");
            }
        }
    }

    // ── 3. Heartbeat ─────────────────────────────────────────────────────────

    @Nested
    @DisplayName("Heartbeat — presence tracking")
    class Heartbeat {

        @Test
        @DisplayName("POST /me/heartbeat returns 200")
        void heartbeat_returns200() throws Exception {
            mockMvc.perform(post("/api/me/heartbeat").with(authentication(authFor(alice))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success", is(true)));
        }

        @Test
        @DisplayName("lastActiveAt is set on UserProfile after heartbeat")
        void heartbeat_setsLastActiveAt() throws Exception {
            UserProfile before = userProfileRepository.findByUserId(alice.getId()).orElseThrow();
            assertNull(before.getLastActiveAt(), "lastActiveAt should be null before heartbeat");

            mockMvc.perform(post("/api/me/heartbeat").with(authentication(authFor(alice))))
                    .andExpect(status().isOk());

            UserProfile after = userProfileRepository.findByUserId(alice.getId()).orElseThrow();
            assertNotNull(after.getLastActiveAt(), "lastActiveAt should be set after heartbeat");
        }

        @Test
        @DisplayName("Heartbeat is idempotent — second call does not move lastActiveAt backwards")
        void heartbeat_idempotent() throws Exception {
            mockMvc.perform(post("/api/me/heartbeat").with(authentication(authFor(alice)))).andReturn();
            UserProfile first = userProfileRepository.findByUserId(alice.getId()).orElseThrow();

            mockMvc.perform(post("/api/me/heartbeat").with(authentication(authFor(alice)))).andReturn();
            UserProfile second = userProfileRepository.findByUserId(alice.getId()).orElseThrow();

            assertFalse(second.getLastActiveAt().isBefore(first.getLastActiveAt()),
                    "Second heartbeat should not move lastActiveAt backwards");
        }
    }

    // ── 4. Mark-as-read ───────────────────────────────────────────────────────

    @Nested
    @DisplayName("Mark-as-read — unread count and readAt")
    class MarkAsRead {

        @Test
        @DisplayName("Unread count drops to 0 after Alice marks conversation as read")
        void markAsRead_unreadCountDropsToZero() throws Exception {
            // Alice sends first to create the conversation
            sendMsg(alice, bob, "Opening message");
            // Bob replies — creates an unread message for Alice
            sendMsg(bob, alice, "Unread for Alice");

            String convId = getConvId(alice);

            // Verify Alice has ≥ 1 unread
            mockMvc.perform(get("/api/messages/conversations").with(authentication(authFor(alice))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data[?(@.id=='" + convId + "')].unreadCount",
                            hasItem(greaterThanOrEqualTo(1))));

            // Alice marks as read
            mockMvc.perform(post("/api/messages/conversations/" + convId + "/read")
                            .with(authentication(authFor(alice))))
                    .andExpect(status().isOk());

            // Unread count should be 0
            mockMvc.perform(get("/api/messages/conversations").with(authentication(authFor(alice))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data[?(@.id=='" + convId + "')].unreadCount",
                            hasItem(0)));
        }

        @Test
        @DisplayName("Bob's messages have readAt stamped after Alice marks as read")
        void markAsRead_stampsReadAt() throws Exception {
            sendMsg(alice, bob, "Hi");
            sendMsg(bob, alice, "Hey back");

            String convId = getConvId(alice);

            mockMvc.perform(post("/api/messages/conversations/" + convId + "/read")
                            .with(authentication(authFor(alice))))
                    .andExpect(status().isOk());

            String body = getConvDetail(alice, convId);
            var messages = objectMapper.readTree(body).path("data").path("messages");
            for (var msg : messages) {
                if (msg.path("senderId").asText().equals(bob.getId().toString())) {
                    assertFalse(msg.path("readAt").isNull(),
                            "Bob's message should have readAt stamped after mark-as-read");
                }
            }
        }
    }

    // ── 5. Edge cases ─────────────────────────────────────────────────────────

    @Nested
    @DisplayName("Edge cases")
    class EdgeCases {

        @Test
        @DisplayName("Charlie (stranger) cannot read Alice ↔ Bob conversation → 403")
        void stranger_cannotReadConversation() throws Exception {
            sendMsg(alice, bob, "Private");
            String convId = getConvId(alice);

            mockMvc.perform(get("/api/messages/conversations/" + convId)
                            .with(authentication(authFor(charlie))))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Sending a message to yourself returns 4xx")
        void sendToSelf_fails() throws Exception {
            SendMessageRequest req = new SendMessageRequest();
            req.setRecipientId(alice.getId());
            req.setContent("Talking to myself");

            mockMvc.perform(post("/api/messages/send")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(req))
                            .with(authentication(authFor(alice))))
                    .andExpect(status().is4xxClientError());
        }

        @Test
        @DisplayName("Unauthenticated request to /messages/conversations → 401/403")
        void unauthenticated_cannotAccessMessages() throws Exception {
            mockMvc.perform(get("/api/messages/conversations"))
                    .andExpect(status().is4xxClientError());
        }
    }
}
