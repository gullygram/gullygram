package com.gullygram.backend.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gullygram.backend.dto.request.FriendRequestDTO;
import com.gullygram.backend.entity.Relationship;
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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.hamcrest.Matchers.*;

/**
 * Integration tests for RelationshipController:
 * friend request send/accept/reject, unfriend, block/unblock, relationship status.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class RelationshipIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private PostRepository postRepository;
    @Autowired private RelationshipRepository relationshipRepository;
    @Autowired private ObjectMapper objectMapper;

    private User userA;
    private User userB;
    private User userC;

    @BeforeEach
    public void setup() {
        postRepository.deleteAll();
        relationshipRepository.deleteAll();
        userRepository.deleteAll();

        userA = userRepository.save(User.builder()
                .email("userA@test.com").passwordHash("hash").phone("1111111111")
                .status(User.UserStatus.ACTIVE).build());
        userB = userRepository.save(User.builder()
                .email("userB@test.com").passwordHash("hash").phone("2222222222")
                .status(User.UserStatus.ACTIVE).build());
        userC = userRepository.save(User.builder()
                .email("userC@test.com").passwordHash("hash").phone("3333333333")
                .status(User.UserStatus.ACTIVE).build());
    }

    private void mockUser(User user) {
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken(user.getId(), null, Collections.emptyList()));
    }

    // ========== SEND FRIEND REQUEST ==========

    @Test
    public void testSendFriendRequest_Success() throws Exception {
        mockUser(userA);

        FriendRequestDTO req = new FriendRequestDTO();
        req.setReceiverId(userB.getId());
        req.setMessage("Let's connect!");

        mockMvc.perform(post("/api/relationships/request")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success", is(true)));
    }

    // ========== ACCEPT FRIEND REQUEST ==========

    @Test
    public void testAcceptFriendRequest_Success() throws Exception {
        // A sends request to B
        Relationship rel = relationshipRepository.save(Relationship.builder()
                .requester(userA).receiver(userB)
                .status(Relationship.RelationshipStatus.REQUESTED)
                .message("Hi!").build());

        // B accepts
        mockUser(userB);
        mockMvc.perform(post("/api/relationships/" + rel.getId() + "/accept"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)));

        // Verify status changed
        Relationship updated = relationshipRepository.findById(rel.getId()).get();
        assert updated.getStatus() == Relationship.RelationshipStatus.ACCEPTED;
    }

    // ========== REJECT FRIEND REQUEST ==========

    @Test
    public void testRejectFriendRequest_Success() throws Exception {
        Relationship rel = relationshipRepository.save(Relationship.builder()
                .requester(userA).receiver(userB)
                .status(Relationship.RelationshipStatus.REQUESTED)
                .message("Hi!").build());

        mockUser(userB);
        mockMvc.perform(post("/api/relationships/" + rel.getId() + "/reject"))
                .andExpect(status().isOk());
    }

    // ========== GET FRIENDS ==========

    @Test
    public void testGetFriends_Empty() throws Exception {
        mockUser(userA);
        mockMvc.perform(get("/api/relationships"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(0)));
    }

    @Test
    public void testGetFriends_AfterAccepting() throws Exception {
        // Create accepted friendship
        relationshipRepository.save(Relationship.builder()
                .requester(userA).receiver(userB)
                .status(Relationship.RelationshipStatus.ACCEPTED).build());

        mockUser(userA);
        mockMvc.perform(get("/api/relationships"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)));
    }

    // ========== GET PENDING REQUESTS ==========

    @Test
    public void testGetPendingRequests() throws Exception {
        relationshipRepository.save(Relationship.builder()
                .requester(userA).receiver(userB)
                .status(Relationship.RelationshipStatus.REQUESTED).build());

        mockUser(userB);
        mockMvc.perform(get("/api/relationships/requests"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)));
    }

    // ========== RELATIONSHIP STATUS ==========

    @Test
    public void testRelationshipStatus_NoRelation() throws Exception {
        mockUser(userA);
        mockMvc.perform(get("/api/relationships/status/" + userC.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").exists());
    }

    // ========== RELATIONSHIP COUNTS ==========

    @Test
    public void testRelationshipCounts() throws Exception {
        // Create one accepted friendship and one pending
        relationshipRepository.save(Relationship.builder()
                .requester(userA).receiver(userB)
                .status(Relationship.RelationshipStatus.ACCEPTED).build());
        relationshipRepository.save(Relationship.builder()
                .requester(userC).receiver(userA)
                .status(Relationship.RelationshipStatus.REQUESTED).build());

        mockUser(userA);
        mockMvc.perform(get("/api/relationships/counts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.friends").exists())
                .andExpect(jsonPath("$.data.pendingRequests").exists());
    }

    // ========== BLOCK/UNBLOCK ==========

    @Test
    public void testBlockUser() throws Exception {
        mockUser(userA);
        mockMvc.perform(post("/api/block/" + userB.getId()))
                .andExpect(status().isOk());
    }
}
