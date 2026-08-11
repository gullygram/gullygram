package com.gullygram.backend.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gullygram.backend.dto.request.CreateCircleRequest;
import com.gullygram.backend.entity.CircleMember;
import com.gullygram.backend.entity.CircleMember.SubscriptionStatus;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.*;
import com.gullygram.backend.service.CircleService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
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

import java.math.BigDecimal;
import java.util.Collections;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration tests for the paid-circle subscription flow over real HTTP +
 * persistence: create a paid circle, trial join, status reporting, and the
 * payment-driven activation that flips a member to ACTIVE.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class PaidCircleIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private PostRepository postRepository;
    @Autowired private CircleRepository circleRepository;
    @Autowired private CircleMemberRepository circleMemberRepository;
    @Autowired private HuddleParticipantRepository huddleParticipantRepository;
    @Autowired private HuddleRepository huddleRepository;
    @Autowired private RelationshipRepository relationshipRepository;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private CircleService circleService;

    private User coach;
    private User joiner;

    @BeforeEach
    public void setup() {
        huddleParticipantRepository.deleteAll();
        huddleRepository.deleteAll();
        circleMemberRepository.deleteAll();
        circleRepository.deleteAll();
        relationshipRepository.deleteAll();
        postRepository.deleteAll();
        userRepository.deleteAll();

        coach = userRepository.save(User.builder()
                .email("coach@test.com").passwordHash("hash").phone("1111111111")
                .status(User.UserStatus.ACTIVE).build());
        joiner = userRepository.save(User.builder()
                .email("joiner@test.com").passwordHash("hash").phone("2222222222")
                .status(User.UserStatus.ACTIVE).build());
    }

    /** Per-request auth — reliable across MockMvc's security filter chain. */
    private UsernamePasswordAuthenticationToken auth(User user) {
        return new UsernamePasswordAuthenticationToken(user.getId(), null, Collections.emptyList());
    }

    private CreateCircleRequest paidRequest(String name) {
        CreateCircleRequest r = new CreateCircleRequest();
        r.setName(name);
        r.setDescription("Weekly paid sessions");
        r.setPublic(true);
        r.setLat(12.97);
        r.setLon(77.75);
        r.setPricePerMonth(new BigDecimal("500"));
        r.setCoachWhatsappNumber("+919812345678");
        r.setCoachBankAccountHolder("Coach");
        r.setCoachBankAccountNumber("123456789012");
        r.setCoachBankIfsc("HDFC0001234");
        r.setTrialSessionsAllowed(2);
        return r;
    }

    private String createCircle(User user, CreateCircleRequest req) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/circles")
                        .with(authentication(auth(user)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).path("id").asText();
    }

    @Test
    @DisplayName("Create paid circle exposes paid flag, trial allowance, and ACTIVE owner")
    public void createPaidCircle_persistsConfig() throws Exception {
        String circleId = createCircle(coach, paidRequest("Whitefield AI Builders"));

        mockMvc.perform(get("/api/circles/" + circleId).with(authentication(auth(coach))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paid", is(true)))
                .andExpect(jsonPath("$.pricePerMonth", is(500)))
                .andExpect(jsonPath("$.trialSessionsAllowed", is(2)))
                .andExpect(jsonPath("$.subscriptionStatus", is("ACTIVE"))); // owner

        CircleMember owner = circleMemberRepository
                .findByCircleIdAndUserId(UUID.fromString(circleId), coach.getId()).orElseThrow();
        assertEquals(SubscriptionStatus.ACTIVE, owner.getSubscriptionStatus());
    }

    @Test
    @DisplayName("Joining a paid circle lands the member in TRIAL")
    public void joinPaidCircle_trialStatus() throws Exception {
        String circleId = createCircle(coach, paidRequest("Paid Circle"));

        mockMvc.perform(post("/api/circles/" + circleId + "/join")
                        .with(authentication(auth(joiner))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/circles/" + circleId).with(authentication(auth(joiner))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subscriptionStatus", is("TRIAL")))
                .andExpect(jsonPath("$.isMember", is(true)));

        CircleMember m = circleMemberRepository
                .findByCircleIdAndUserId(UUID.fromString(circleId), joiner.getId()).orElseThrow();
        assertEquals(SubscriptionStatus.TRIAL, m.getSubscriptionStatus());
    }

    @Test
    @DisplayName("Joining a free circle lands the member in FREE")
    public void joinFreeCircle_freeStatus() throws Exception {
        CreateCircleRequest free = new CreateCircleRequest();
        free.setName("Free Circle");
        free.setDescription("No charge");
        free.setPublic(true);
        free.setLat(12.97);
        free.setLon(77.75);
        String circleId = createCircle(coach, free);

        mockMvc.perform(post("/api/circles/" + circleId + "/join")
                        .with(authentication(auth(joiner))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/circles/" + circleId).with(authentication(auth(joiner))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paid", is(false)))
                .andExpect(jsonPath("$.subscriptionStatus", is("FREE")));
    }

    @Test
    @DisplayName("Payment-driven activation flips a TRIAL member to ACTIVE with a 30-day expiry")
    public void activateSubscription_flipsTrialToActive() throws Exception {
        String circleIdStr = createCircle(coach, paidRequest("Activatable Circle"));
        UUID circleId = UUID.fromString(circleIdStr);

        mockMvc.perform(post("/api/circles/" + circleId + "/join")
                        .with(authentication(auth(joiner))))
                .andExpect(status().isOk());

        // Simulate the post-payment hook PaymentService invokes on a verified order.
        circleService.activateCircleSubscription(circleId, joiner.getId());

        CircleMember m = circleMemberRepository
                .findByCircleIdAndUserId(circleId, joiner.getId()).orElseThrow();
        assertEquals(SubscriptionStatus.ACTIVE, m.getSubscriptionStatus());
        assertNotNull(m.getSubscriptionExpiresAt());
        assertTrue(m.getSubscriptionExpiresAt().isAfter(java.time.LocalDateTime.now().plusDays(29)));

        mockMvc.perform(get("/api/circles/" + circleId).with(authentication(auth(joiner))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subscriptionStatus", is("ACTIVE")));
    }

    @Test
    @DisplayName("Trial member does not receive the community invite URL")
    public void trialMember_communityInviteHidden() throws Exception {
        CreateCircleRequest req = paidRequest("Gated Circle");
        req.setCommunityInviteUrl("https://chat.whatsapp.com/secret");
        String circleId = createCircle(coach, req);

        mockMvc.perform(post("/api/circles/" + circleId + "/join")
                        .with(authentication(auth(joiner))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/circles/" + circleId).with(authentication(auth(joiner))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subscriptionStatus", is("TRIAL")))
                .andExpect(jsonPath("$.communityInviteUrl", nullValue()));
    }
}
