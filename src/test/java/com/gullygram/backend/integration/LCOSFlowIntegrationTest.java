package com.gullygram.backend.integration;

import com.gullygram.backend.dto.request.CreateCircleRequest;
import com.gullygram.backend.dto.request.CreateHuddleRequest;
import com.gullygram.backend.dto.request.SignupRequest;
import com.gullygram.backend.entity.Circle;
import com.gullygram.backend.entity.Huddle;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.entity.UserProfile;
import com.gullygram.backend.repository.CircleRepository;
import com.gullygram.backend.repository.HuddleRepository;
import com.gullygram.backend.repository.UserProfileRepository;
import com.gullygram.backend.repository.UserRepository;
import com.gullygram.backend.service.AuthService;
import com.gullygram.backend.service.CircleService;
import com.gullygram.backend.service.FeedService;
import com.gullygram.backend.service.HuddleService;
import com.gullygram.backend.dto.FeedItemDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

@SpringBootTest
@Transactional
public class LCOSFlowIntegrationTest {

    @Autowired
    private AuthService authService;

    @Autowired
    private CircleService circleService;

    @Autowired
    private HuddleService huddleService;

    @Autowired
    private FeedService feedService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserProfileRepository userProfileRepository;

    @Autowired
    private CircleRepository circleRepository;

    @Autowired
    private HuddleRepository huddleRepository;

    private User hostUser;
    private User participantUser;
    private UserProfile hostProfile;
    private UserProfile participantProfile;

    @BeforeEach
    void setUp() {
        hostUser = createTestUser("host@gullygram.com", "+1234567890", "Host Alias");
        hostProfile = userProfileRepository.findByUserId(hostUser.getId()).orElseThrow();
        
        participantUser = createTestUser("participant@gullygram.com", "+0987654321", "Participant Alias");
        participantProfile = userProfileRepository.findByUserId(participantUser.getId()).orElseThrow();
    }

    private User createTestUser(String email, String phone, String alias) {
        SignupRequest request = new SignupRequest();
        request.setEmail(email);
        request.setPhone(phone);
        request.setPassword("password123");
        request.setRealName(alias + " Real");
        request.setAlias(alias);
        request.setAccountType("INDIVIDUAL");
        
        // This creates both User and UserProfile
        authService.signup(request);
        return userRepository.findByEmail(email).orElseThrow();
    }

    @Test
    void testFullLCOSFlow() {
        // Step 1: Host creates a Circle
        CreateCircleRequest circleRequest = new CreateCircleRequest();
        circleRequest.setName("Bug Bash Circle");
        circleRequest.setDescription("A circle for testing the LCOS flow.");
        circleRequest.setLat(12.9716); 
        circleRequest.setLon(77.5946); 

        com.gullygram.backend.dto.response.CircleResponse circle = assertDoesNotThrow(() -> 
            circleService.createCircle(hostUser, circleRequest)
        );

        assertThat(circle).isNotNull();
        assertThat(circle.getCreatedBy()).isEqualTo(hostUser.getId());

        // Step 2: Host creates a Huddle
        CreateHuddleRequest huddleRequest = new CreateHuddleRequest();
        huddleRequest.setTitle("Bug Bash Huddle");
        huddleRequest.setDescription("Let's test the LCOS flow.");
        huddleRequest.setLat(12.9716); // Bangalore lat
        huddleRequest.setLon(77.5946); // Bangalore lon
        huddleRequest.setMaxParticipants(5);
        huddleRequest.setStartTime(LocalDateTime.now().plusHours(2));
        huddleRequest.setEndTime(LocalDateTime.now().plusHours(4));
        huddleRequest.setGenderFilter(Huddle.GenderFilter.EVERYONE);
        huddleRequest.setCircleId(circle.getId());

        com.gullygram.backend.dto.response.HuddleResponse huddle = assertDoesNotThrow(() -> 
            huddleService.createHuddle(hostUser.getId(), huddleRequest)
        );

        assertThat(huddle).isNotNull();
        // Host should auto-join during creation
        assertThat(huddle.isJoined()).isTrue();

        // Step 3: Participant views the Feed near the Huddle
        com.gullygram.backend.dto.response.FeedResponse feed = feedService.getFeed(participantUser.getId(), 12.9716, 77.5946, 50, false, 0, 10);
        
        assertThat(feed.getItems()).isNotEmpty();
        boolean foundHuddle = feed.getItems().stream()
                .filter(item -> FeedItemDto.FeedItemType.HUDDLE.equals(item.getType()))
                .anyMatch(item -> ((com.gullygram.backend.dto.response.HuddleResponse) item.getPayload()).getId().equals(huddle.getId()));
        assertThat(foundHuddle).isTrue();

        // Step 4: Participant joins the Huddle
        assertDoesNotThrow(() -> 
            huddleService.joinHuddle(huddle.getId(), participantUser.getId())
        );
        
        // Step 5: RSVPing the huddle of a free + public circle auto-joins the Circle —
        // no explicit join needed (this is what makes the WhatsApp share funnel work).
        List<com.gullygram.backend.dto.response.CircleResponse> participantCircles = circleService.getMyCircles(participantUser);
        boolean isMember = participantCircles.stream()
                .anyMatch(c -> c.getId().equals(circle.getId()));
        assertThat(isMember)
                .as("RSVPing a free public circle huddle should auto-join the participant into the circle")
                .isTrue();
    }
}
