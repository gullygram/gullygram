package com.gullygram.backend.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gullygram.backend.dto.FeedItemDto;
import com.gullygram.backend.entity.Circle;
import com.gullygram.backend.entity.Huddle;
import com.gullygram.backend.entity.HuddleParticipant;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.CircleRepository;
import com.gullygram.backend.repository.HuddleParticipantRepository;
import com.gullygram.backend.repository.HuddleRepository;
import com.gullygram.backend.repository.PostRepository;
import com.gullygram.backend.repository.UserRepository;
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

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.hamcrest.Matchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class LCOSFeedIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private HuddleRepository huddleRepository;

    @Autowired
    private CircleRepository circleRepository;
    
    @Autowired
    private HuddleParticipantRepository huddleParticipantRepository;

    @Autowired
    private PostRepository postRepository;

    private User testUser;

    @BeforeEach
    public void setup() {
        huddleParticipantRepository.deleteAll();
        huddleRepository.deleteAll();
        circleRepository.deleteAll();
        postRepository.deleteAll();
        userRepository.deleteAll();

        testUser = userRepository.save(User.builder()
                .email("test@lcos.com")
                .passwordHash("hash")
                .phone("9999999999")
                .status(User.UserStatus.ACTIVE)
                .build());

        mockUser(testUser);
    }

    private void mockUser(User user) {
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken(user.getId(), null, Collections.emptyList())
        );
    }

    @Test
    public void testActiveZoneFeed_ThreeLayers() throws Exception {
        // --- SETUP DATA ---

        // 1. Layer 1: Urgent Huddle (Starts in 2 hours)
        Huddle urgentHuddle = huddleRepository.save(Huddle.builder()
                .creator(testUser).title("URGENT: Badminton")
                .lat(12.9716).lon(77.5946)
                .startTime(LocalDateTime.now().plusHours(2)) // Urgent!
                .endTime(LocalDateTime.now().plusHours(4))
                .status(Huddle.HuddleStatus.OPEN)
                .maxParticipants(4)
                .genderFilter(Huddle.GenderFilter.EVERYONE)
                .build());

        // 2. Layer 1: Less Urgent Huddle (Starts in 10 hours)
        Huddle soonHuddle = huddleRepository.save(Huddle.builder()
                .creator(testUser).title("Evening Chess")
                .lat(12.9716).lon(77.5946)
                .startTime(LocalDateTime.now().plusHours(10)) 
                .endTime(LocalDateTime.now().plusHours(12))
                .status(Huddle.HuddleStatus.OPEN)
                .maxParticipants(4)
                .genderFilter(Huddle.GenderFilter.EVERYONE)
                .build());

        // 3. Layer 2: Recurring Circle
        circleRepository.save(Circle.builder()
                .name("Saturday Runners")
                .description("We run every Sat")
                .lat(12.9716).lon(77.5946)
                .isPublic(true)
                .pricePerMonth(BigDecimal.ZERO)
                .createdBy(testUser)
                .build());

        // 4. Layer 3: Past Completed Huddle (Proof)
        Huddle pastHuddle = huddleRepository.save(Huddle.builder()
                .creator(testUser).title("Old Huddle")
                .lat(12.9716).lon(77.5946)
                .startTime(LocalDateTime.now().minusDays(2))
                .endTime(LocalDateTime.now().minusDays(2).plusHours(2))
                .status(Huddle.HuddleStatus.COMPLETED)
                .maxParticipants(4)
                .genderFilter(Huddle.GenderFilter.EVERYONE)
                .build());
        
        // Add participants to past huddle for stats
        huddleParticipantRepository.save(HuddleParticipant.builder().huddle(pastHuddle).user(testUser).status(HuddleParticipant.ParticipantStatus.JOINED).build());


        // --- ASSERTIONS ---

        mockMvc.perform(get("/api/feed")
                .param("lat", "12.9716")
                .param("lon", "77.5946")
                .param("radius", "10"))
                .andExpect(status().isOk())
                
                // Expect Items
                .andExpect(jsonPath("$.data.items", hasSize(greaterThanOrEqualTo(3))))
                
                // Assert Item 1 is URGENT Huddle (Layer 1 Top)
                .andExpect(jsonPath("$.data.items[0].type", is("HUDDLE")))
                .andExpect(jsonPath("$.data.items[0].payload.title", is("URGENT: Badminton")))
                
                // Assert Item 2 is Less Urgent Huddle
                .andExpect(jsonPath("$.data.items[1].type", is("HUDDLE")))
                .andExpect(jsonPath("$.data.items[1].payload.title", is("Evening Chess")))

                 // Assert Item 3 is Circle (Layer 2)
                 // Note: Sort order might vary slightly based on scoring but Huddles should beat Circles generally if < 12h
                .andExpect(jsonPath("$.data.items[?(@.type == 'CIRCLE_recurr')]").exists())
                
                // Assert Proof exists (Layer 3)
                .andExpect(jsonPath("$.data.items[?(@.type == 'PROOF_OF_LIFE')]").exists())
                .andExpect(jsonPath("$.data.items[?(@.type == 'PROOF_OF_LIFE')].payload.huddlesCompletedLast7Days", hasItem(1)));
    }

    @Test
    public void testGhostTownFeed_OnlyProof() throws Exception {
        // No active huddles. No circles.
        
        // Only past completed data
         Huddle pastHuddle = huddleRepository.save(Huddle.builder()
                .creator(testUser).title("Ancient Huddle")
                .lat(12.9716).lon(77.5946)
                .startTime(LocalDateTime.now().minusDays(1))
                .endTime(LocalDateTime.now().minusDays(1).plusHours(2))
                .status(Huddle.HuddleStatus.COMPLETED)
                .maxParticipants(4)
                .genderFilter(Huddle.GenderFilter.EVERYONE)
                .build());
         huddleParticipantRepository.save(HuddleParticipant.builder().huddle(pastHuddle).user(testUser).status(HuddleParticipant.ParticipantStatus.JOINED).build());

        mockMvc.perform(get("/api/feed")
                .param("lat", "12.9716")
                .param("lon", "77.5946"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.items[0].type", is("PROOF_OF_LIFE")))
                .andExpect(jsonPath("$.data.items[0].payload.huddlesCompletedLast7Days", is(1)));
    }
}
