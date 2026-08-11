package com.gullygram.backend.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gullygram.backend.dto.request.CircleBroadcastRequest;
import com.gullygram.backend.entity.Circle;
import com.gullygram.backend.entity.CircleMember;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.UUID;

import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class CircleBroadcastIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private CircleRepository circleRepository;
    @Autowired private CircleMemberRepository circleMemberRepository;
    @Autowired private ConversationRepository conversationRepository;
    @Autowired private MessageRepository messageRepository;
    @Autowired private RelationshipRepository relationshipRepository;
    @Autowired private PostRepository postRepository;
    @Autowired private HuddleRepository huddleRepository;
    @Autowired private HuddleParticipantRepository huddleParticipantRepository;
    @Autowired private ObjectMapper objectMapper;

    private User owner;
    private User member1;
    private User member2;
    private User stranger;
    private Circle circle;

    @BeforeEach
    public void setup() {
        // FK-safe Cleanup
        messageRepository.deleteAll();
        conversationRepository.deleteAll();
        huddleParticipantRepository.deleteAll();
        huddleRepository.deleteAll();
        circleMemberRepository.deleteAll();
        circleRepository.deleteAll();
        relationshipRepository.deleteAll();
        postRepository.deleteAll();
        userRepository.deleteAll();

        owner = userRepository.save(User.builder().email("owner@test.com").passwordHash("hash").phone("1").status(User.UserStatus.ACTIVE).build());
        member1 = userRepository.save(User.builder().email("m1@test.com").passwordHash("hash").phone("2").status(User.UserStatus.ACTIVE).build());
        member2 = userRepository.save(User.builder().email("m2@test.com").passwordHash("hash").phone("3").status(User.UserStatus.ACTIVE).build());
        stranger = userRepository.save(User.builder().email("stranger@test.com").passwordHash("hash").phone("4").status(User.UserStatus.ACTIVE).build());

        circle = circleRepository.save(Circle.builder().name("Test Circle").createdBy(owner).lat(0.0).lon(0.0).build());

        circleMemberRepository.save(CircleMember.builder().circle(circle).user(owner).role(CircleMember.CircleRole.OWNER).subscriptionStatus(CircleMember.SubscriptionStatus.ACTIVE).build());
        circleMemberRepository.save(CircleMember.builder().circle(circle).user(member1).role(CircleMember.CircleRole.MEMBER).subscriptionStatus(CircleMember.SubscriptionStatus.FREE).build());
        circleMemberRepository.save(CircleMember.builder().circle(circle).user(member2).role(CircleMember.CircleRole.MEMBER).subscriptionStatus(CircleMember.SubscriptionStatus.FREE).build());
    }

    private void mockUser(User user) {
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken(user.getId(), null, Collections.emptyList()));
    }

    @Test
    public void testBroadcast_OwnerSucceeds() throws Exception {
        mockUser(owner);
        CircleBroadcastRequest req = new CircleBroadcastRequest("Global Announcement");

        mockMvc.perform(post("/api/circles/" + circle.getId() + "/broadcast")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.messagesSent", is(2)));

        // Verify messages in DB
        assertEquals(2, messageRepository.count());
    }

    @Test
    public void testBroadcast_MemberForbidden() throws Exception {
        mockUser(member1);
        CircleBroadcastRequest req = new CircleBroadcastRequest("Sneaky Broadcast");

        mockMvc.perform(post("/api/circles/" + circle.getId() + "/broadcast")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());
    }

    @Test
    public void testBroadcast_StrangerForbidden() throws Exception {
        mockUser(stranger);
        CircleBroadcastRequest req = new CircleBroadcastRequest("Intruder");

        mockMvc.perform(post("/api/circles/" + circle.getId() + "/broadcast")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());
    }

    @Test
    public void testBroadcast_EmptyContent_BadRequest() throws Exception {
        mockUser(owner);
        CircleBroadcastRequest req = new CircleBroadcastRequest("");

        mockMvc.perform(post("/api/circles/" + circle.getId() + "/broadcast")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());
    }
}
