package com.gullygram.backend.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gullygram.backend.dto.request.CreateHuddleRequest;
import com.gullygram.backend.entity.Huddle;
import com.gullygram.backend.entity.HuddleParticipant;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.entity.Notification;
import com.gullygram.backend.repository.HuddleParticipantRepository;
import com.gullygram.backend.repository.HuddleRepository;
import com.gullygram.backend.repository.NotificationRepository;
import com.gullygram.backend.repository.UserRepository;
import com.gullygram.backend.repository.PostRepository;
import com.gullygram.backend.repository.CircleRepository;
import com.gullygram.backend.repository.CircleMemberRepository;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class HuddleIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private HuddleRepository huddleRepository;

    @Autowired
    private PostRepository postRepository;

    @Autowired
    private CircleRepository circleRepository;

    @Autowired
    private CircleMemberRepository circleMemberRepository;

    @Autowired
    private HuddleParticipantRepository huddleParticipantRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private ObjectMapper objectMapper;

    private User creator;
    private User joiner;
    private User outsider;

    @BeforeEach
    public void setup() {
        notificationRepository.deleteAll();
        huddleParticipantRepository.deleteAll();
        huddleRepository.deleteAll();
        circleMemberRepository.deleteAll();
        circleRepository.deleteAll();
        postRepository.deleteAll();
        userRepository.deleteAll();

        // Create Users
        creator = userRepository.save(User.builder()
                .email("creator@test.com").passwordHash("hash").phone("1234567890").status(User.UserStatus.ACTIVE).build());
        
        joiner = userRepository.save(User.builder()
                .email("joiner@test.com").passwordHash("hash").phone("0987654321").status(User.UserStatus.ACTIVE).build());

        outsider = userRepository.save(User.builder()
                .email("outsider@test.com").passwordHash("hash").phone("1122334455").status(User.UserStatus.ACTIVE).build());
    }

    private void mockUser(User user) {
        // Manually setting security context for @CurrentUser resolution
        // Assuming the custom argument resolver uses the Principal or authentication details
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken(user.getId(), null, Collections.emptyList())
        );
    }

    @Test
    public void testCreateHuddle_Success() throws Exception {
        mockUser(creator);

        CreateHuddleRequest request = new CreateHuddleRequest();
        request.setTitle("Badminton Match");
        request.setDescription("Looking for 2 players");
        request.setLat(12.9716);
        request.setLon(77.5946);
        request.setLocationName("Cubbon Park");
        request.setStartTime(LocalDateTime.now().plusHours(2));
        request.setEndTime(LocalDateTime.now().plusHours(4));
        request.setMaxParticipants(4);
        request.setGenderFilter(Huddle.GenderFilter.EVERYONE);

        mockMvc.perform(post("/api/huddles")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title", is("Badminton Match")))
                .andExpect(jsonPath("$.isJoined", is(true))) // Creator should auto-join
                .andExpect(jsonPath("$.currentParticipants", is(1)));
        
        // Verify DB
        assertEquals(1, huddleRepository.count());
    }

    @Test
    public void testCreateHuddle_PastTime_ShouldFail() throws Exception {
        mockUser(creator);

        CreateHuddleRequest request = new CreateHuddleRequest();
        request.setTitle("Past Event");
        request.setLat(12.9716);
        request.setLon(77.5946);
        request.setStartTime(LocalDateTime.now().minusHours(1)); // PAST
        request.setEndTime(LocalDateTime.now().plusHours(1));

        mockMvc.perform(post("/api/huddles")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    public void testGeospatialFiltering() throws Exception {
        // 1. Create Huddle in Bangalore (Central)
        Huddle blrHuddle = huddleRepository.save(Huddle.builder()
                .creator(creator).title("Bangalore Huddle")
                .lat(12.9716).lon(77.5946)
                .startTime(LocalDateTime.now().plusHours(1)).endTime(LocalDateTime.now().plusHours(2))
                .status(Huddle.HuddleStatus.OPEN).maxParticipants(10).genderFilter(Huddle.GenderFilter.EVERYONE)
                .build());

        // 2. Create Huddle in Delhi (Far away)
        huddleRepository.save(Huddle.builder()
                .creator(creator).title("Delhi Huddle")
                .lat(28.7041).lon(77.1025)
                .startTime(LocalDateTime.now().plusHours(1)).endTime(LocalDateTime.now().plusHours(2))
                .status(Huddle.HuddleStatus.OPEN).maxParticipants(10).genderFilter(Huddle.GenderFilter.EVERYONE)
                .build());

        mockUser(joiner);

        // 3. Search near Bangalore (Radius 10km) -> Should find 1
        mockMvc.perform(get("/api/huddles")
                .param("lat", "12.9716")
                .param("lon", "77.5946")
                .param("radius", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title", is("Bangalore Huddle")));

        // 4. Search near Mumbai (Far from both) -> Should find 0
        mockMvc.perform(get("/api/huddles")
                .param("lat", "19.0760")
                .param("lon", "72.8777")
                .param("radius", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    public void testJoinAndLeaveHuddle() throws Exception {
        // Create Huddle
        Huddle huddle = huddleRepository.save(Huddle.builder()
                .creator(creator).title("Join Me")
                .lat(12.9716).lon(77.5946)
                .startTime(LocalDateTime.now().plusHours(1)).endTime(LocalDateTime.now().plusHours(2))
                .status(Huddle.HuddleStatus.OPEN).maxParticipants(5).genderFilter(Huddle.GenderFilter.EVERYONE)
                .build());
        
        // Auto-join creator manually for test setup consistency (Service does it, but we used Repo here)
        huddleParticipantRepository.save(HuddleParticipant.builder().huddle(huddle).user(creator).status(HuddleParticipant.ParticipantStatus.JOINED).build());

        mockUser(joiner);

        // 1. Join
        mockMvc.perform(post("/api/huddles/" + huddle.getId() + "/join"))
                .andExpect(status().isOk());

        // Verify participant count
        assertEquals(2, huddleParticipantRepository.countByHuddleIdAndStatus(huddle.getId(), HuddleParticipant.ParticipantStatus.JOINED));
        
        // 2. Idempotent Join (Join again) - Should not error, count remains same
        mockMvc.perform(post("/api/huddles/" + huddle.getId() + "/join"))
                .andExpect(status().isOk());
        assertEquals(2, huddleParticipantRepository.countByHuddleIdAndStatus(huddle.getId(), HuddleParticipant.ParticipantStatus.JOINED));

        // 3. Leave
        mockMvc.perform(post("/api/huddles/" + huddle.getId() + "/leave"))
                .andExpect(status().isOk());
        
        assertEquals(1, huddleParticipantRepository.countByHuddleIdAndStatus(huddle.getId(), HuddleParticipant.ParticipantStatus.JOINED));
        
        // Verify status is LEFT
        assertTrue(huddleParticipantRepository.findByHuddleIdAndUserId(huddle.getId(), joiner.getId()).get().getStatus() == HuddleParticipant.ParticipantStatus.LEFT);
    }

    @Test
    public void testMaxParticipantsLimit() throws Exception {
        // Create Huddle with Max 1 (Creator takes 1 slot)
        Huddle huddle = huddleRepository.save(Huddle.builder()
                .creator(creator).title("Exclusive")
                .lat(12.9716).lon(77.5946)
                .startTime(LocalDateTime.now().plusHours(1)).endTime(LocalDateTime.now().plusHours(2))
                .status(Huddle.HuddleStatus.OPEN).maxParticipants(1).genderFilter(Huddle.GenderFilter.EVERYONE)
                .build());
        huddleParticipantRepository.save(HuddleParticipant.builder().huddle(huddle).user(creator).status(HuddleParticipant.ParticipantStatus.JOINED).build());

        mockUser(joiner);

        // Try to join (Should fail as 1/1 is taken)
        mockMvc.perform(post("/api/huddles/" + huddle.getId() + "/join"))
                .andExpect(status().isBadRequest());
    }

    // ============================================================
    // INTENSIVE TEST CASES - Edge Cases & Validation
    // ============================================================

    @Test
    public void testJoinCancelledHuddle_ShouldFail() throws Exception {
        // Create a CANCELLED huddle
        Huddle huddle = huddleRepository.save(Huddle.builder()
                .creator(creator).title("Cancelled Event")
                .lat(12.9716).lon(77.5946)
                .startTime(LocalDateTime.now().plusHours(1)).endTime(LocalDateTime.now().plusHours(2))
                .status(Huddle.HuddleStatus.CANCELLED).maxParticipants(10).genderFilter(Huddle.GenderFilter.EVERYONE)
                .build());

        mockUser(joiner);

        mockMvc.perform(post("/api/huddles/" + huddle.getId() + "/join"))
                .andExpect(status().isBadRequest());
    }

    @Test
    public void testJoinCompletedHuddle_ShouldFail() throws Exception {
        // Create a COMPLETED huddle
        Huddle huddle = huddleRepository.save(Huddle.builder()
                .creator(creator).title("Finished Event")
                .lat(12.9716).lon(77.5946)
                .startTime(LocalDateTime.now().minusHours(3)).endTime(LocalDateTime.now().minusHours(1))
                .status(Huddle.HuddleStatus.COMPLETED).maxParticipants(10).genderFilter(Huddle.GenderFilter.EVERYONE)
                .build());

        mockUser(joiner);

        mockMvc.perform(post("/api/huddles/" + huddle.getId() + "/join"))
                .andExpect(status().isBadRequest());
    }

    @Test
    public void testJoinFullHuddle_ShouldFail() throws Exception {
        // Create a FULL huddle
        Huddle huddle = huddleRepository.save(Huddle.builder()
                .creator(creator).title("Full House")
                .lat(12.9716).lon(77.5946)
                .startTime(LocalDateTime.now().plusHours(1)).endTime(LocalDateTime.now().plusHours(2))
                .status(Huddle.HuddleStatus.FULL).maxParticipants(2).genderFilter(Huddle.GenderFilter.EVERYONE)
                .build());
        huddleParticipantRepository.save(HuddleParticipant.builder().huddle(huddle).user(creator).status(HuddleParticipant.ParticipantStatus.JOINED).build());
        huddleParticipantRepository.save(HuddleParticipant.builder().huddle(huddle).user(outsider).status(HuddleParticipant.ParticipantStatus.JOINED).build());

        mockUser(joiner);

        mockMvc.perform(post("/api/huddles/" + huddle.getId() + "/join"))
                .andExpect(status().isBadRequest());
    }

    @Test
    public void testRejoinAfterLeaving() throws Exception {
        // Create Huddle
        Huddle huddle = huddleRepository.save(Huddle.builder()
                .creator(creator).title("Rejoin Test")
                .lat(12.9716).lon(77.5946)
                .startTime(LocalDateTime.now().plusHours(1)).endTime(LocalDateTime.now().plusHours(2))
                .status(Huddle.HuddleStatus.OPEN).maxParticipants(5).genderFilter(Huddle.GenderFilter.EVERYONE)
                .build());
        huddleParticipantRepository.save(HuddleParticipant.builder().huddle(huddle).user(creator).status(HuddleParticipant.ParticipantStatus.JOINED).build());

        mockUser(joiner);

        // 1. Join
        mockMvc.perform(post("/api/huddles/" + huddle.getId() + "/join"))
                .andExpect(status().isOk());
        assertEquals(2, huddleParticipantRepository.countByHuddleIdAndStatus(huddle.getId(), HuddleParticipant.ParticipantStatus.JOINED));

        // 2. Leave
        mockMvc.perform(post("/api/huddles/" + huddle.getId() + "/leave"))
                .andExpect(status().isOk());
        assertEquals(1, huddleParticipantRepository.countByHuddleIdAndStatus(huddle.getId(), HuddleParticipant.ParticipantStatus.JOINED));

        // 3. Rejoin
        mockMvc.perform(post("/api/huddles/" + huddle.getId() + "/join"))
                .andExpect(status().isOk());
        assertEquals(2, huddleParticipantRepository.countByHuddleIdAndStatus(huddle.getId(), HuddleParticipant.ParticipantStatus.JOINED));

        // Verify status changed back to JOINED
        assertEquals(HuddleParticipant.ParticipantStatus.JOINED, 
                huddleParticipantRepository.findByHuddleIdAndUserId(huddle.getId(), joiner.getId()).get().getStatus());
    }

    @Test
    public void testCreatorCannotLeaveOwnHuddle() throws Exception {
        // Create Huddle
        Huddle huddle = huddleRepository.save(Huddle.builder()
                .creator(creator).title("Creator Leave Test")
                .lat(12.9716).lon(77.5946)
                .startTime(LocalDateTime.now().plusHours(1)).endTime(LocalDateTime.now().plusHours(2))
                .status(Huddle.HuddleStatus.OPEN).maxParticipants(5).genderFilter(Huddle.GenderFilter.EVERYONE)
                .build());
        huddleParticipantRepository.save(HuddleParticipant.builder().huddle(huddle).user(creator).status(HuddleParticipant.ParticipantStatus.JOINED).build());

        mockUser(creator);

        // The service now cancels the huddle when the creator leaves, so it returns 200 OK
        mockMvc.perform(post("/api/huddles/" + huddle.getId() + "/leave"))
                .andExpect(status().isOk());
                
        Huddle updatedHuddle = huddleRepository.findById(huddle.getId()).get();
        assertEquals(Huddle.HuddleStatus.CANCELLED, updatedHuddle.getStatus());
    }

    @Test
    public void testCreateHuddle_EndTimeBeforeStartTime_ShouldFail() throws Exception {
        mockUser(creator);

        CreateHuddleRequest request = new CreateHuddleRequest();
        request.setTitle("Invalid Time Range");
        request.setLat(12.9716);
        request.setLon(77.5946);
        request.setStartTime(LocalDateTime.now().plusHours(5));
        request.setEndTime(LocalDateTime.now().plusHours(2)); // End before start!

        mockMvc.perform(post("/api/huddles")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    public void testCreateHuddle_InvalidCoordinates_ShouldFail() throws Exception {
        mockUser(creator);

        CreateHuddleRequest request = new CreateHuddleRequest();
        request.setTitle("Invalid Location");
        request.setLat(999.0); // Invalid latitude
        request.setLon(77.5946);
        request.setStartTime(LocalDateTime.now().plusHours(1));
        request.setEndTime(LocalDateTime.now().plusHours(2));

        mockMvc.perform(post("/api/huddles")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    public void testGeospatialFiltering_MultipleDistances() throws Exception {
        // Create huddles at different distances from Bangalore center (12.9716, 77.5946)
        
        // Very close (1km) - Electronic City approx
        huddleRepository.save(Huddle.builder()
                .creator(creator).title("1km Away")
                .lat(12.9786).lon(77.5946)
                .startTime(LocalDateTime.now().plusHours(1)).endTime(LocalDateTime.now().plusHours(2))
                .status(Huddle.HuddleStatus.OPEN).maxParticipants(10).genderFilter(Huddle.GenderFilter.EVERYONE)
                .build());

        // Medium distance (~5km) - Whitefield approx
        huddleRepository.save(Huddle.builder()
                .creator(creator).title("5km Away")
                .lat(12.9716).lon(77.6446)
                .startTime(LocalDateTime.now().plusHours(1)).endTime(LocalDateTime.now().plusHours(2))
                .status(Huddle.HuddleStatus.OPEN).maxParticipants(10).genderFilter(Huddle.GenderFilter.EVERYONE)
                .build());

        // Far (~15km)
        huddleRepository.save(Huddle.builder()
                .creator(creator).title("15km Away")
                .lat(12.8716).lon(77.7446)
                .startTime(LocalDateTime.now().plusHours(1)).endTime(LocalDateTime.now().plusHours(2))
                .status(Huddle.HuddleStatus.OPEN).maxParticipants(10).genderFilter(Huddle.GenderFilter.EVERYONE)
                .build());

        mockUser(joiner);

        // Search with 2km radius - should find 1
        mockMvc.perform(get("/api/huddles")
                .param("lat", "12.9716")
                .param("lon", "77.5946")
                .param("radius", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title", is("1km Away")));

        // Search with 10km radius - should find 2
        mockMvc.perform(get("/api/huddles")
                .param("lat", "12.9716")
                .param("lon", "77.5946")
                .param("radius", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        // Search with 20km radius - should find all 3
        mockMvc.perform(get("/api/huddles")
                .param("lat", "12.9716")
                .param("lon", "77.5946")
                .param("radius", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)));
    }

    @Test
    public void testHuddleResponseContainsAllFields() throws Exception {
        mockUser(creator);

        CreateHuddleRequest request = new CreateHuddleRequest();
        request.setTitle("Full Response Test");
        request.setDescription("Testing all response fields");
        request.setLat(12.9716);
        request.setLon(77.5946);
        request.setLocationName("Test Location");
        request.setStartTime(LocalDateTime.now().plusHours(2));
        request.setEndTime(LocalDateTime.now().plusHours(4));
        request.setMaxParticipants(10);
        request.setGenderFilter(Huddle.GenderFilter.EVERYONE);

        mockMvc.perform(post("/api/huddles")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.title", is("Full Response Test")))
                .andExpect(jsonPath("$.description", is("Testing all response fields")))
                .andExpect(jsonPath("$.lat", is(12.9716)))
                .andExpect(jsonPath("$.lon", is(77.5946)))
                .andExpect(jsonPath("$.locationName", is("Test Location")))
                .andExpect(jsonPath("$.startTime").exists())
                .andExpect(jsonPath("$.endTime").exists())
                .andExpect(jsonPath("$.maxParticipants", is(10)))
                .andExpect(jsonPath("$.genderFilter", is("EVERYONE")))
                .andExpect(jsonPath("$.status", is("OPEN")))
                .andExpect(jsonPath("$.creator").exists())
                .andExpect(jsonPath("$.currentParticipants", is(1)))
                .andExpect(jsonPath("$.isJoined", is(true)));
    }

    @Test
    public void testJoinNonExistentHuddle_ShouldFail() throws Exception {
        mockUser(joiner);

        UUID fakeId = UUID.randomUUID();
        mockMvc.perform(post("/api/huddles/" + fakeId + "/join"))
                .andExpect(status().isNotFound());
    }

    @Test
    public void testLeaveNonExistentHuddle_ShouldFail() throws Exception {
        mockUser(joiner);

        UUID fakeId = UUID.randomUUID();
        // Attempting to leave a non-existent huddle throws BAD_REQUEST "Not joined" 
        // because we check participation first
        mockMvc.perform(post("/api/huddles/" + fakeId + "/leave"))
                .andExpect(status().isBadRequest());
    }

    @Test
    public void testLeaveHuddleNotJoined_ShouldHandleGracefully() throws Exception {
        // Create Huddle that joiner hasn't joined
        Huddle huddle = huddleRepository.save(Huddle.builder()
                .creator(creator).title("Not Joined")
                .lat(12.9716).lon(77.5946)
                .startTime(LocalDateTime.now().plusHours(1)).endTime(LocalDateTime.now().plusHours(2))
                .status(Huddle.HuddleStatus.OPEN).maxParticipants(5).genderFilter(Huddle.GenderFilter.EVERYONE)
                .build());
        huddleParticipantRepository.save(HuddleParticipant.builder().huddle(huddle).user(creator).status(HuddleParticipant.ParticipantStatus.JOINED).build());

        mockUser(joiner);

        // Try to leave without joining first
        mockMvc.perform(post("/api/huddles/" + huddle.getId() + "/leave"))
                .andExpect(status().isBadRequest());
    }

    @Test
    public void testFilterExpiredHuddles() throws Exception {
        // Create an expired huddle (end time in the past)
        huddleRepository.save(Huddle.builder()
                .creator(creator).title("Expired Huddle")
                .lat(12.9716).lon(77.5946)
                .startTime(LocalDateTime.now().minusHours(3)).endTime(LocalDateTime.now().minusHours(1))
                .status(Huddle.HuddleStatus.OPEN).maxParticipants(10).genderFilter(Huddle.GenderFilter.EVERYONE)
                .build());

        // Create a current huddle
        huddleRepository.save(Huddle.builder()
                .creator(creator).title("Current Huddle")
                .lat(12.9716).lon(77.5946)
                .startTime(LocalDateTime.now().plusHours(1)).endTime(LocalDateTime.now().plusHours(2))
                .status(Huddle.HuddleStatus.OPEN).maxParticipants(10).genderFilter(Huddle.GenderFilter.EVERYONE)
                .build());

        mockUser(joiner);

        // Should only return the current huddle, not the expired one
        mockMvc.perform(get("/api/huddles")
                .param("lat", "12.9716")
                .param("lon", "77.5946")
                .param("radius", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title", is("Current Huddle")));
    }

    @Test
    public void testCreateHuddle_EmptyTitle_ShouldFail() throws Exception {
        mockUser(creator);

        CreateHuddleRequest request = new CreateHuddleRequest();
        request.setTitle(""); // Empty title
        request.setLat(12.9716);
        request.setLon(77.5946);
        request.setStartTime(LocalDateTime.now().plusHours(1));
        request.setEndTime(LocalDateTime.now().plusHours(2));

        mockMvc.perform(post("/api/huddles")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    public void testCreateHuddle_ZeroMaxParticipants_ShouldFail() throws Exception {
        mockUser(creator);

        CreateHuddleRequest request = new CreateHuddleRequest();
        request.setTitle("Zero Participants");
        request.setLat(12.9716);
        request.setLon(77.5946);
        request.setStartTime(LocalDateTime.now().plusHours(1));
        request.setEndTime(LocalDateTime.now().plusHours(2));
        request.setMaxParticipants(0); // Invalid

        mockMvc.perform(post("/api/huddles")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    public void testMultipleUsersJoinSequentially() throws Exception {
        // Create Huddle with capacity for 5
        Huddle huddle = huddleRepository.save(Huddle.builder()
                .creator(creator).title("Group Activity")
                .lat(12.9716).lon(77.5946)
                .startTime(LocalDateTime.now().plusHours(1)).endTime(LocalDateTime.now().plusHours(2))
                .status(Huddle.HuddleStatus.OPEN).maxParticipants(5).genderFilter(Huddle.GenderFilter.EVERYONE)
                .build());
        huddleParticipantRepository.save(HuddleParticipant.builder().huddle(huddle).user(creator).status(HuddleParticipant.ParticipantStatus.JOINED).build());

        // User 1 joins
        mockUser(joiner);
        mockMvc.perform(post("/api/huddles/" + huddle.getId() + "/join"))
                .andExpect(status().isOk());

        // User 2 joins
        mockUser(outsider);
        mockMvc.perform(post("/api/huddles/" + huddle.getId() + "/join"))
                .andExpect(status().isOk());

        // Verify endpoint works correctly for participants
        mockMvc.perform(get("/api/huddles/" + huddle.getId() + "/participants"))
                .andExpect(status().isOk());
    }

    @Test
    public void testSoftDeletedHuddlesAreNotReturned() throws Exception {
        // Create a soft-deleted huddle
        Huddle deletedHuddle = Huddle.builder()
                .creator(creator).title("Deleted Huddle")
                .lat(12.9716).lon(77.5946)
                .startTime(LocalDateTime.now().plusHours(1)).endTime(LocalDateTime.now().plusHours(2))
                .status(Huddle.HuddleStatus.OPEN).maxParticipants(10).genderFilter(Huddle.GenderFilter.EVERYONE)
                .build();
        deletedHuddle.softDelete();
        huddleRepository.save(deletedHuddle);

        // Create a normal huddle
        huddleRepository.save(Huddle.builder()
                .creator(creator).title("Active Huddle")
                .lat(12.9716).lon(77.5946)
                .startTime(LocalDateTime.now().plusHours(1)).endTime(LocalDateTime.now().plusHours(2))
                .status(Huddle.HuddleStatus.OPEN).maxParticipants(10).genderFilter(Huddle.GenderFilter.EVERYONE)
                .build());

        mockUser(joiner);

        // Should only return the active huddle
        mockMvc.perform(get("/api/huddles")
                .param("lat", "12.9716")
                .param("lon", "77.5946")
                .param("radius", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title", is("Active Huddle")));
    }

    // ============================================================
    // CIRCLE MEMBERSHIP GATE TESTS (Bug #2 Fix)
    // ============================================================

    @Test
    public void testJoinCircleHuddle_NonMember_ShouldReturn403() throws Exception {
        // PAID circle: auto-join must never bypass payment — a non-member stays hard-gated.
        com.gullygram.backend.entity.Circle circle = circleRepository.save(
                com.gullygram.backend.entity.Circle.builder()
                        .name("Test Circle " + UUID.randomUUID())
                        .description("Test circle")
                        .isPublic(true)
                        .pricePerMonth(new java.math.BigDecimal("199"))
                        .lat(12.9716).lon(77.5946)
                        .createdBy(creator)
                        .build());

        // Add creator as circle member (OWNER)
        circleMemberRepository.save(
                com.gullygram.backend.entity.CircleMember.builder()
                        .circle(circle).user(creator)
                        .role(com.gullygram.backend.entity.CircleMember.CircleRole.OWNER)
                        .subscriptionStatus(com.gullygram.backend.entity.CircleMember.SubscriptionStatus.ACTIVE)
                        .build());

        // Create a huddle linked to the circle
        Huddle huddle = huddleRepository.save(Huddle.builder()
                .creator(creator).title("Circle Exclusive Huddle").circle(circle)
                .lat(12.9716).lon(77.5946)
                .startTime(LocalDateTime.now().plusHours(1)).endTime(LocalDateTime.now().plusHours(2))
                .status(Huddle.HuddleStatus.OPEN).maxParticipants(10).genderFilter(Huddle.GenderFilter.EVERYONE)
                .build());
        huddleParticipantRepository.save(HuddleParticipant.builder()
                .huddle(huddle).user(creator).status(HuddleParticipant.ParticipantStatus.JOINED).build());

        // outsider is NOT a member of the paid circle → should get 403
        mockUser(outsider);

        mockMvc.perform(post("/api/huddles/" + huddle.getId() + "/join"))
                .andExpect(status().isForbidden());
    }

    @Test
    public void testJoinCircleHuddle_NonMemberFreePublicCircle_AutoJoinsAndSucceeds() throws Exception {
        // FREE + public circle: a non-member RSVPing the huddle is auto-joined into the circle.
        com.gullygram.backend.entity.Circle circle = circleRepository.save(
                com.gullygram.backend.entity.Circle.builder()
                        .name("Free Circle " + UUID.randomUUID())
                        .description("Open to all")
                        .isPublic(true)
                        .pricePerMonth(java.math.BigDecimal.ZERO)
                        .lat(12.9716).lon(77.5946)
                        .createdBy(creator)
                        .build());
        circleMemberRepository.save(
                com.gullygram.backend.entity.CircleMember.builder()
                        .circle(circle).user(creator)
                        .role(com.gullygram.backend.entity.CircleMember.CircleRole.OWNER)
                        .subscriptionStatus(com.gullygram.backend.entity.CircleMember.SubscriptionStatus.ACTIVE)
                        .build());

        Huddle huddle = huddleRepository.save(Huddle.builder()
                .creator(creator).title("Open Huddle").circle(circle)
                .lat(12.9716).lon(77.5946)
                .startTime(LocalDateTime.now().plusHours(1)).endTime(LocalDateTime.now().plusHours(2))
                .status(Huddle.HuddleStatus.OPEN).maxParticipants(10).genderFilter(Huddle.GenderFilter.EVERYONE)
                .build());
        huddleParticipantRepository.save(HuddleParticipant.builder()
                .huddle(huddle).user(creator).status(HuddleParticipant.ParticipantStatus.JOINED).build());

        // outsider is NOT a member — RSVP should auto-join them into the free public circle
        mockUser(outsider);
        mockMvc.perform(post("/api/huddles/" + huddle.getId() + "/join"))
                .andExpect(status().isOk());

        assertTrue(circleMemberRepository.existsByCircleIdAndUserId(circle.getId(), outsider.getId()),
                "RSVPing a free public circle huddle must create a circle_members row for the joiner");
    }

    @Test
    public void testJoinCircleHuddle_Member_ShouldSucceed() throws Exception {
        // Create a circle
        com.gullygram.backend.entity.Circle circle = circleRepository.save(
                com.gullygram.backend.entity.Circle.builder()
                        .name("Member Circle " + UUID.randomUUID())
                        .description("For members")
                        .isPublic(true)
                        .pricePerMonth(java.math.BigDecimal.ZERO)
                        .lat(12.9716).lon(77.5946)
                        .createdBy(creator)
                        .build());

        // Add creator as OWNER + joiner as MEMBER
        circleMemberRepository.save(
                com.gullygram.backend.entity.CircleMember.builder()
                        .circle(circle).user(creator)
                        .role(com.gullygram.backend.entity.CircleMember.CircleRole.OWNER)
                        .subscriptionStatus(com.gullygram.backend.entity.CircleMember.SubscriptionStatus.ACTIVE)
                        .build());
        circleMemberRepository.save(
                com.gullygram.backend.entity.CircleMember.builder()
                        .circle(circle).user(joiner)
                        .role(com.gullygram.backend.entity.CircleMember.CircleRole.MEMBER)
                        .subscriptionStatus(com.gullygram.backend.entity.CircleMember.SubscriptionStatus.FREE)
                        .build());

        // Create a circle-linked huddle
        Huddle huddle = huddleRepository.save(Huddle.builder()
                .creator(creator).title("Member Huddle").circle(circle)
                .lat(12.9716).lon(77.5946)
                .startTime(LocalDateTime.now().plusHours(1)).endTime(LocalDateTime.now().plusHours(2))
                .status(Huddle.HuddleStatus.OPEN).maxParticipants(10).genderFilter(Huddle.GenderFilter.EVERYONE)
                .build());
        huddleParticipantRepository.save(HuddleParticipant.builder()
                .huddle(huddle).user(creator).status(HuddleParticipant.ParticipantStatus.JOINED).build());

        // joiner IS a circle member → should succeed
        mockUser(joiner);

        mockMvc.perform(post("/api/huddles/" + huddle.getId() + "/join"))
                .andExpect(status().isOk());

        assertEquals(2, huddleParticipantRepository.countByHuddleIdAndStatus(
                huddle.getId(), HuddleParticipant.ParticipantStatus.JOINED));
    }

    @Test
    public void testCircleHuddleResponse_ContainsCircleFields() throws Exception {
        // Create a circle
        com.gullygram.backend.entity.Circle circle = circleRepository.save(
                com.gullygram.backend.entity.Circle.builder()
                        .name("Response Check Circle " + UUID.randomUUID())
                        .description("Testing response fields")
                        .isPublic(true)
                        .pricePerMonth(java.math.BigDecimal.ZERO)
                        .lat(12.9716).lon(77.5946)
                        .createdBy(creator)
                        .build());

        circleMemberRepository.save(
                com.gullygram.backend.entity.CircleMember.builder()
                        .circle(circle).user(creator)
                        .role(com.gullygram.backend.entity.CircleMember.CircleRole.OWNER)
                        .subscriptionStatus(com.gullygram.backend.entity.CircleMember.SubscriptionStatus.ACTIVE)
                        .build());

        mockUser(creator);

        CreateHuddleRequest request = new CreateHuddleRequest();
        request.setTitle("Circle Event Test");
        request.setDescription("Created from a circle");
        request.setLat(12.9716);
        request.setLon(77.5946);
        request.setLocationName("Test Location");
        request.setStartTime(LocalDateTime.now().plusHours(2));
        request.setEndTime(LocalDateTime.now().plusHours(4));
        request.setMaxParticipants(10);
        request.setGenderFilter(Huddle.GenderFilter.EVERYONE);
        request.setCircleId(circle.getId());
        request.setPhotoUrl("https://example.com/proof.jpg");

        mockMvc.perform(post("/api/huddles")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.circleId", is(circle.getId().toString())))
                .andExpect(jsonPath("$.circleName", is(circle.getName())))
                .andExpect(jsonPath("$.photoUrl", is("https://example.com/proof.jpg")));
    }

    @Test
    public void testQuickStartHuddle_CircleFieldsAreNull() throws Exception {
        mockUser(creator);

        CreateHuddleRequest request = new CreateHuddleRequest();
        request.setTitle("Quick Start Huddle");
        request.setDescription("No circle linked");
        request.setLat(12.9716);
        request.setLon(77.5946);
        request.setLocationName("Park");
        request.setStartTime(LocalDateTime.now().plusHours(2));
        request.setEndTime(LocalDateTime.now().plusHours(4));
        request.setMaxParticipants(5);
        request.setGenderFilter(Huddle.GenderFilter.EVERYONE);

        mockMvc.perform(post("/api/huddles")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.circleId").doesNotExist())
                .andExpect(jsonPath("$.circleName").doesNotExist())
                .andExpect(jsonPath("$.photoUrl").doesNotExist());
    }

    // ============================================================
    // EDIT HUDDLE TESTS (Bug #3 Fix)
    // ============================================================

    @Test
    public void testUpdateHuddle_Success() throws Exception {
        mockUser(creator);

        Huddle huddle = huddleRepository.save(Huddle.builder()
                .creator(creator).title("Original Title")
                .lat(12.9716).lon(77.5946)
                .locationName("Generic Park")
                .startTime(LocalDateTime.now().plusHours(1)).endTime(LocalDateTime.now().plusHours(2))
                .status(Huddle.HuddleStatus.OPEN).maxParticipants(10).genderFilter(Huddle.GenderFilter.EVERYONE)
                .build());

        com.gullygram.backend.dto.request.UpdateHuddleRequest request = new com.gullygram.backend.dto.request.UpdateHuddleRequest();
        request.setTitle("Updated Title");
        request.setDescription("Updated Description");
        request.setLocationName("Kadugodi Tree Park");
        request.setStartTime(LocalDateTime.now().plusHours(3));
        request.setEndTime(LocalDateTime.now().plusHours(4));
        request.setMaxParticipants(20);
        request.setGenderFilter(Huddle.GenderFilter.EVERYONE);

        mockMvc.perform(put("/api/huddles/" + huddle.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title", is("Updated Title")))
                .andExpect(jsonPath("$.locationName", is("Kadugodi Tree Park")))
                .andExpect(jsonPath("$.maxParticipants", is(20)));

        Huddle updated = huddleRepository.findById(huddle.getId()).get();
        assertEquals("Kadugodi Tree Park", updated.getLocationName());
        assertEquals("Updated Title", updated.getTitle());
    }

    @Test
    public void testUpdateHuddle_NotCreator_ShouldFail() throws Exception {
        Huddle huddle = huddleRepository.save(Huddle.builder()
                .creator(creator).title("Creator's Huddle")
                .lat(12.9716).lon(77.5946)
                .locationName("Generic Park")
                .startTime(LocalDateTime.now().plusHours(1)).endTime(LocalDateTime.now().plusHours(2))
                .status(Huddle.HuddleStatus.OPEN).maxParticipants(10).genderFilter(Huddle.GenderFilter.EVERYONE)
                .build());

        mockUser(outsider); // Not the creator

        com.gullygram.backend.dto.request.UpdateHuddleRequest request = new com.gullygram.backend.dto.request.UpdateHuddleRequest();
        request.setTitle("Hacked Title");
        request.setLocationName("Hacked Location");
        request.setStartTime(LocalDateTime.now().plusHours(2));
        request.setEndTime(LocalDateTime.now().plusHours(3));
        request.setMaxParticipants(5);
        request.setGenderFilter(Huddle.GenderFilter.EVERYONE);

        mockMvc.perform(put("/api/huddles/" + huddle.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    // ============================================================
    // AFTER-ACTION REPORT TESTS
    // ============================================================

    private Huddle completedHuddleWithAttendance(boolean joinerCheckedIn, boolean outsiderCheckedIn) {
        Huddle huddle = huddleRepository.save(Huddle.builder()
                .creator(creator).title("Saturday Run")
                .lat(12.9716).lon(77.5946).locationName("Cubbon Park")
                .startTime(LocalDateTime.now().minusHours(3)).endTime(LocalDateTime.now().minusHours(1))
                .status(Huddle.HuddleStatus.COMPLETED).maxParticipants(10).genderFilter(Huddle.GenderFilter.EVERYONE)
                .build());
        huddleParticipantRepository.save(HuddleParticipant.builder()
                .huddle(huddle).user(creator).status(HuddleParticipant.ParticipantStatus.JOINED)
                .checkedIn(true).checkedInAt(LocalDateTime.now().minusHours(2).plusMinutes(2)).build());
        huddleParticipantRepository.save(HuddleParticipant.builder()
                .huddle(huddle).user(joiner).status(HuddleParticipant.ParticipantStatus.JOINED)
                .checkedIn(joinerCheckedIn)
                .checkedInAt(joinerCheckedIn ? LocalDateTime.now().minusHours(2).plusMinutes(10) : null).build());
        huddleParticipantRepository.save(HuddleParticipant.builder()
                .huddle(huddle).user(outsider).status(HuddleParticipant.ParticipantStatus.JOINED)
                .checkedIn(outsiderCheckedIn)
                .checkedInAt(outsiderCheckedIn ? LocalDateTime.now().minusHours(2).plusMinutes(15) : null).build());
        return huddle;
    }

    @Test
    public void testReport_HuddleNotCompleted_ShouldFail() throws Exception {
        Huddle huddle = huddleRepository.save(Huddle.builder()
                .creator(creator).title("Still Open")
                .lat(12.9716).lon(77.5946)
                .startTime(LocalDateTime.now().plusHours(1)).endTime(LocalDateTime.now().plusHours(2))
                .status(Huddle.HuddleStatus.OPEN).maxParticipants(10).genderFilter(Huddle.GenderFilter.EVERYONE)
                .build());
        mockUser(creator);

        mockMvc.perform(get("/api/huddles/" + huddle.getId() + "/report"))
                .andExpect(status().isBadRequest());
    }

    @Test
    public void testReport_AdminViewer_SeesAttendeesAndNoShows() throws Exception {
        // creator + joiner checked in; outsider joined but no-show
        Huddle huddle = completedHuddleWithAttendance(true, false);
        mockUser(creator);

        mockMvc.perform(get("/api/huddles/" + huddle.getId() + "/report"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.viewerIsAdmin", is(true)))
                .andExpect(jsonPath("$.totalJoined", is(3)))
                .andExpect(jsonPath("$.totalCheckedIn", is(2)))
                .andExpect(jsonPath("$.attendanceRatePercent", is(67)))
                // attendees ordered by check-in time → creator first (earliest), joiner second
                .andExpect(jsonPath("$.attendees", hasSize(2)))
                .andExpect(jsonPath("$.attendees[0].arrivalPosition", is(1)))
                .andExpect(jsonPath("$.attendees[1].arrivalPosition", is(2)))
                // no-show list visible to admin
                .andExpect(jsonPath("$.noShows", hasSize(1)))
                .andExpect(jsonPath("$.noShows[0].userId", is(outsider.getId().toString())))
                .andExpect(jsonPath("$.viewerCheckedIn", is(true)))
                .andExpect(jsonPath("$.viewerArrivalPosition", is(1)));
    }

    @Test
    public void testReport_ParticipantViewer_NoNoShowList() throws Exception {
        // huddle has no circle → joiner is a plain participant, not an admin
        Huddle huddle = completedHuddleWithAttendance(true, true);
        mockUser(joiner);

        mockMvc.perform(get("/api/huddles/" + huddle.getId() + "/report"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.viewerIsAdmin", is(false)))
                .andExpect(jsonPath("$.noShows", hasSize(0)))
                .andExpect(jsonPath("$.viewerCheckedIn", is(true)))
                // creator at +2min, joiner at +10min, outsider at +15min → joiner is 2nd
                .andExpect(jsonPath("$.viewerArrivalPosition", is(2)));
    }

    @Test
    public void testReport_NoShowViewer_NullArrivalPosition() throws Exception {
        Huddle huddle = completedHuddleWithAttendance(false, true);
        mockUser(joiner); // joiner did not check in

        mockMvc.perform(get("/api/huddles/" + huddle.getId() + "/report"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.viewerCheckedIn", is(false)))
                .andExpect(jsonPath("$.viewerArrivalPosition").value(nullValue()));
    }

    @Test
    public void testCompleteHuddle_SendsHuddleEndedNotifications() throws Exception {
        Huddle huddle = huddleRepository.save(Huddle.builder()
                .creator(creator).title("Wrap Up Run")
                .lat(12.9716).lon(77.5946)
                .startTime(LocalDateTime.now().minusHours(2)).endTime(LocalDateTime.now().minusHours(1))
                .status(Huddle.HuddleStatus.OPEN).maxParticipants(10).genderFilter(Huddle.GenderFilter.EVERYONE)
                .build());
        huddleParticipantRepository.save(HuddleParticipant.builder()
                .huddle(huddle).user(creator).status(HuddleParticipant.ParticipantStatus.JOINED).build());
        huddleParticipantRepository.save(HuddleParticipant.builder()
                .huddle(huddle).user(joiner).status(HuddleParticipant.ParticipantStatus.JOINED).build());

        mockUser(creator);
        mockMvc.perform(post("/api/huddles/" + huddle.getId() + "/complete"))
                .andExpect(status().isOk());

        var ended = notificationRepository.findAll().stream()
                .filter(n -> n.getType() == Notification.NotificationType.HUDDLE_ENDED)
                .filter(n -> huddle.getId().equals(n.getEntityId()))
                .toList();
        // creator + joiner → 2 notifications, creator not duplicated
        assertEquals(2, ended.size());
        var recipients = ended.stream().map(n -> n.getUser().getId()).toList();
        assertTrue(recipients.contains(creator.getId()));
        assertTrue(recipients.contains(joiner.getId()));
    }

    @Test
    public void testGetCircleHuddles_ReturnsAllStatusesNewestFirst() throws Exception {
        com.gullygram.backend.entity.Circle circle = circleRepository.save(
                com.gullygram.backend.entity.Circle.builder()
                        .name("History Circle " + UUID.randomUUID())
                        .description("Has past and future huddles")
                        .isPublic(true)
                        .pricePerMonth(java.math.BigDecimal.ZERO)
                        .lat(12.9716).lon(77.5946)
                        .createdBy(creator)
                        .build());
        circleMemberRepository.save(com.gullygram.backend.entity.CircleMember.builder()
                .circle(circle).user(creator)
                .role(com.gullygram.backend.entity.CircleMember.CircleRole.OWNER)
                .subscriptionStatus(com.gullygram.backend.entity.CircleMember.SubscriptionStatus.ACTIVE)
                .build());

        huddleRepository.save(Huddle.builder()
                .creator(creator).title("Past Huddle").circle(circle)
                .lat(12.9716).lon(77.5946)
                .startTime(LocalDateTime.now().minusDays(2)).endTime(LocalDateTime.now().minusDays(2).plusHours(1))
                .status(Huddle.HuddleStatus.COMPLETED).maxParticipants(10).genderFilter(Huddle.GenderFilter.EVERYONE)
                .build());
        huddleRepository.save(Huddle.builder()
                .creator(creator).title("Future Huddle").circle(circle)
                .lat(12.9716).lon(77.5946)
                .startTime(LocalDateTime.now().plusDays(1)).endTime(LocalDateTime.now().plusDays(1).plusHours(1))
                .status(Huddle.HuddleStatus.OPEN).maxParticipants(10).genderFilter(Huddle.GenderFilter.EVERYONE)
                .build());
        // a huddle in a different circle should NOT appear
        com.gullygram.backend.entity.Circle other = circleRepository.save(
                com.gullygram.backend.entity.Circle.builder()
                        .name("Other Circle " + UUID.randomUUID()).isPublic(true)
                        .pricePerMonth(java.math.BigDecimal.ZERO).lat(12.9).lon(77.5).createdBy(creator).build());
        huddleRepository.save(Huddle.builder()
                .creator(creator).title("Other Circle Huddle").circle(other)
                .lat(12.9).lon(77.5)
                .startTime(LocalDateTime.now().plusHours(1)).endTime(LocalDateTime.now().plusHours(2))
                .status(Huddle.HuddleStatus.OPEN).maxParticipants(10).genderFilter(Huddle.GenderFilter.EVERYONE)
                .build());

        mockUser(creator);
        mockMvc.perform(get("/api/huddles/circle/" + circle.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                // ordered by startTime DESC → Future Huddle first
                .andExpect(jsonPath("$[0].title", is("Future Huddle")))
                .andExpect(jsonPath("$[1].title", is("Past Huddle")));
    }

    // ============================================================
    // A1 + A2 — ADMIN role + per-huddle host (co-host model)
    // ============================================================

    /** Builds a circle with creator=OWNER and the given users in the given roles. */
    private com.gullygram.backend.entity.Circle circleWith(
            String name,
            User owner,
            java.util.Map<User, com.gullygram.backend.entity.CircleMember.CircleRole> extras) {
        com.gullygram.backend.entity.Circle circle = circleRepository.save(
                com.gullygram.backend.entity.Circle.builder()
                        .name(name + " " + UUID.randomUUID())
                        .description("test")
                        .isPublic(true)
                        .pricePerMonth(java.math.BigDecimal.ZERO)
                        .lat(12.9716).lon(77.5946)
                        .createdBy(owner)
                        .build());
        circleMemberRepository.save(com.gullygram.backend.entity.CircleMember.builder()
                .circle(circle).user(owner)
                .role(com.gullygram.backend.entity.CircleMember.CircleRole.OWNER)
                .subscriptionStatus(com.gullygram.backend.entity.CircleMember.SubscriptionStatus.ACTIVE)
                .build());
        for (var e : extras.entrySet()) {
            circleMemberRepository.save(com.gullygram.backend.entity.CircleMember.builder()
                    .circle(circle).user(e.getKey()).role(e.getValue())
                    .subscriptionStatus(com.gullygram.backend.entity.CircleMember.SubscriptionStatus.FREE)
                    .build());
        }
        return circle;
    }

    private com.gullygram.backend.dto.request.UpdateHuddleRequest validUpdate(String title) {
        com.gullygram.backend.dto.request.UpdateHuddleRequest r = new com.gullygram.backend.dto.request.UpdateHuddleRequest();
        r.setTitle(title);
        r.setDescription("updated");
        r.setLocationName("Updated Park");
        r.setStartTime(LocalDateTime.now().plusHours(3));
        r.setEndTime(LocalDateTime.now().plusHours(4));
        r.setMaxParticipants(20);
        r.setGenderFilter(Huddle.GenderFilter.EVERYONE);
        return r;
    }

    /** A1: a circle ADMIN — not the creator, not the host — can edit any huddle in their circle. */
    @Test
    public void testUpdateHuddle_CircleAdmin_CanEditAnotherUsersHuddle() throws Exception {
        // creator owns the circle, joiner is ADMIN, outsider is just a MEMBER
        com.gullygram.backend.entity.Circle circle = circleWith("A1 Circle", creator, java.util.Map.of(
                joiner, com.gullygram.backend.entity.CircleMember.CircleRole.ADMIN,
                outsider, com.gullygram.backend.entity.CircleMember.CircleRole.MEMBER));

        Huddle huddle = huddleRepository.save(Huddle.builder()
                .creator(creator).title("Creator's Huddle").circle(circle)
                .lat(12.9716).lon(77.5946).locationName("Park")
                .startTime(LocalDateTime.now().plusHours(1)).endTime(LocalDateTime.now().plusHours(2))
                .status(Huddle.HuddleStatus.OPEN).maxParticipants(10).genderFilter(Huddle.GenderFilter.EVERYONE)
                .build());

        mockUser(joiner); // ADMIN, not creator, not host

        mockMvc.perform(put("/api/huddles/" + huddle.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(validUpdate("Edited by ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title", is("Edited by ADMIN")));
    }

    /** A2: the per-huddle host can edit even though they're a plain MEMBER on the circle. */
    @Test
    public void testUpdateHuddle_Host_CanEditEvenIfPlainMember() throws Exception {
        com.gullygram.backend.entity.Circle circle = circleWith("A2 Circle", creator, java.util.Map.of(
                joiner, com.gullygram.backend.entity.CircleMember.CircleRole.MEMBER));

        // joiner is the host on this huddle
        Huddle huddle = huddleRepository.save(Huddle.builder()
                .creator(creator).host(joiner).title("Host Huddle").circle(circle)
                .lat(12.9716).lon(77.5946).locationName("Park")
                .startTime(LocalDateTime.now().plusHours(1)).endTime(LocalDateTime.now().plusHours(2))
                .status(Huddle.HuddleStatus.OPEN).maxParticipants(10).genderFilter(Huddle.GenderFilter.EVERYONE)
                .build());

        mockUser(joiner); // host, plain MEMBER on the circle

        mockMvc.perform(put("/api/huddles/" + huddle.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(validUpdate("Edited by Host"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title", is("Edited by Host")));
    }

    /** Plain MEMBER who is neither creator nor host gets 403. */
    @Test
    public void testUpdateHuddle_PlainMember_Forbidden() throws Exception {
        com.gullygram.backend.entity.Circle circle = circleWith("A1 Member Guard", creator, java.util.Map.of(
                outsider, com.gullygram.backend.entity.CircleMember.CircleRole.MEMBER));

        Huddle huddle = huddleRepository.save(Huddle.builder()
                .creator(creator).title("Creator's Huddle").circle(circle)
                .lat(12.9716).lon(77.5946).locationName("Park")
                .startTime(LocalDateTime.now().plusHours(1)).endTime(LocalDateTime.now().plusHours(2))
                .status(Huddle.HuddleStatus.OPEN).maxParticipants(10).genderFilter(Huddle.GenderFilter.EVERYONE)
                .build());

        mockUser(outsider); // plain MEMBER, not creator, not host, not ADMIN

        mockMvc.perform(put("/api/huddles/" + huddle.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(validUpdate("Hacked Title"))))
                .andExpect(status().isForbidden());
    }

    /** A2 validation: hostUserId pointing at a non-circle-member → 400. */
    @Test
    public void testCreateHuddle_HostUserIdMustBeCircleMember() throws Exception {
        // creator owns the circle; outsider is NOT a member
        com.gullygram.backend.entity.Circle circle = circleWith("A2 Host Guard", creator, java.util.Map.of());

        mockUser(creator);

        CreateHuddleRequest request = new CreateHuddleRequest();
        request.setTitle("Saturday Run");
        request.setDescription("First open weekend");
        request.setLat(12.9716);
        request.setLon(77.5946);
        request.setLocationName("Cubbon Park");
        request.setStartTime(LocalDateTime.now().plusHours(2));
        request.setEndTime(LocalDateTime.now().plusHours(4));
        request.setMaxParticipants(10);
        request.setGenderFilter(Huddle.GenderFilter.EVERYONE);
        request.setCircleId(circle.getId());
        request.setHostUserId(outsider.getId()); // outsider is not a circle member

        mockMvc.perform(post("/api/huddles")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    // ── PATCH /circles/{id}/members/{userId}/role — OWNER promotes/demotes ─────────────────

    /** OWNER promotes a MEMBER to ADMIN, then the promoted user can edit a circle huddle.
     *
     *  NOTE: tests are wrapped in @Transactional. A 403 thrown via
     *  ResponseStatusException inside the same Hibernate session marks the
     *  current tx rollback-only, which then poisons subsequent reads. So we
     *  do the OWNER promotion FIRST (clean tx), then verify edit rights — the
     *  test still proves the promote-and-edit flow end-to-end.
     */
    @Test
    public void testRoleUpdate_OwnerPromotesToAdmin_AdminThenEdits() throws Exception {
        com.gullygram.backend.entity.Circle circle = circleWith("Role Update", creator, java.util.Map.of(
                joiner, com.gullygram.backend.entity.CircleMember.CircleRole.MEMBER));

        Huddle huddle = huddleRepository.save(Huddle.builder()
                .creator(creator).title("Pre-promotion Huddle").circle(circle)
                .lat(12.9716).lon(77.5946).locationName("Park")
                .startTime(LocalDateTime.now().plusHours(1)).endTime(LocalDateTime.now().plusHours(2))
                .status(Huddle.HuddleStatus.OPEN).maxParticipants(10).genderFilter(Huddle.GenderFilter.EVERYONE)
                .build());

        // Step 1 — OWNER promotes joiner from MEMBER to ADMIN
        mockUser(creator);
        mockMvc.perform(patch("/api/circles/" + circle.getId() + "/members/" + joiner.getId() + "/role")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role", is("ADMIN")));

        // Step 2 — now-ADMIN joiner can edit a huddle they didn't create
        mockUser(joiner);
        mockMvc.perform(put("/api/huddles/" + huddle.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(validUpdate("Admin-edited"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title", is("Admin-edited")));
    }

    /** Non-OWNER (ADMIN) cannot call the role endpoint. */
    @Test
    public void testRoleUpdate_AdminCannotChangeRoles() throws Exception {
        com.gullygram.backend.entity.Circle circle = circleWith("Role Guard", creator, java.util.Map.of(
                joiner, com.gullygram.backend.entity.CircleMember.CircleRole.ADMIN,
                outsider, com.gullygram.backend.entity.CircleMember.CircleRole.MEMBER));

        // joiner is ADMIN, tries to promote outsider — should 403
        mockUser(joiner);
        mockMvc.perform(patch("/api/circles/" + circle.getId() + "/members/" + outsider.getId() + "/role")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isForbidden());
    }

    /** Demotion path: starts joiner as ADMIN, OWNER demotes to MEMBER, response echoes MEMBER. */
    @Test
    public void testRoleUpdate_DemoteAdminToMember() throws Exception {
        com.gullygram.backend.entity.Circle circle = circleWith("Demote", creator, java.util.Map.of(
                joiner, com.gullygram.backend.entity.CircleMember.CircleRole.ADMIN));

        mockUser(creator);
        mockMvc.perform(patch("/api/circles/" + circle.getId() + "/members/" + joiner.getId() + "/role")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"role\":\"MEMBER\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role", is("MEMBER")));
    }

    /** Cannot reassign the OWNER role through the role endpoint. */
    @Test
    public void testRoleUpdate_CannotChangeOwnerRole() throws Exception {
        com.gullygram.backend.entity.Circle circle = circleWith("Owner Guard", creator, java.util.Map.of(
                joiner, com.gullygram.backend.entity.CircleMember.CircleRole.ADMIN));

        mockUser(creator);
        mockMvc.perform(patch("/api/circles/" + circle.getId() + "/members/" + creator.getId() + "/role")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"role\":\"MEMBER\"}"))
                .andExpect(status().isBadRequest());
    }

    /** Plain MEMBER cannot schedule a huddle for the circle — operator-only gate. */
    @Test
    public void testCreateHuddle_PlainMember_ForbiddenOnCircleHuddle() throws Exception {
        com.gullygram.backend.entity.Circle circle = circleWith("Member Create Guard", creator, java.util.Map.of(
                joiner, com.gullygram.backend.entity.CircleMember.CircleRole.MEMBER));

        mockUser(joiner);

        CreateHuddleRequest request = new CreateHuddleRequest();
        request.setTitle("Member tries to schedule");
        request.setDescription("should 403");
        request.setLat(12.9716);
        request.setLon(77.5946);
        request.setLocationName("Cubbon Park");
        request.setStartTime(LocalDateTime.now().plusHours(2));
        request.setEndTime(LocalDateTime.now().plusHours(4));
        request.setMaxParticipants(10);
        request.setGenderFilter(Huddle.GenderFilter.EVERYONE);
        request.setCircleId(circle.getId());

        mockMvc.perform(post("/api/huddles")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    /** ADMIN can schedule a circle huddle (mirror of the edit-huddle ADMIN rule). */
    @Test
    public void testCreateHuddle_Admin_CanScheduleCircleHuddle() throws Exception {
        com.gullygram.backend.entity.Circle circle = circleWith("Admin Create OK", creator, java.util.Map.of(
                joiner, com.gullygram.backend.entity.CircleMember.CircleRole.ADMIN));

        mockUser(joiner);

        CreateHuddleRequest request = new CreateHuddleRequest();
        request.setTitle("Admin-scheduled Run");
        request.setDescription("admin can do this");
        request.setLat(12.9716);
        request.setLon(77.5946);
        request.setLocationName("Cubbon Park");
        request.setStartTime(LocalDateTime.now().plusHours(2));
        request.setEndTime(LocalDateTime.now().plusHours(4));
        request.setMaxParticipants(10);
        request.setGenderFilter(Huddle.GenderFilter.EVERYONE);
        request.setCircleId(circle.getId());

        mockMvc.perform(post("/api/huddles")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title", is("Admin-scheduled Run")));
    }

    /** A2 happy path: creating with hostUserId of a valid circle member → 200 + host echoed in response. */
    @Test
    public void testCreateHuddle_WithValidHostUserId_PersistsHost() throws Exception {
        com.gullygram.backend.entity.Circle circle = circleWith("A2 Host Happy", creator, java.util.Map.of(
                joiner, com.gullygram.backend.entity.CircleMember.CircleRole.MEMBER));

        mockUser(creator);

        CreateHuddleRequest request = new CreateHuddleRequest();
        request.setTitle("Saturday Run");
        request.setDescription("Solemate weekly");
        request.setLat(12.9716);
        request.setLon(77.5946);
        request.setLocationName("Cubbon Park");
        request.setStartTime(LocalDateTime.now().plusHours(2));
        request.setEndTime(LocalDateTime.now().plusHours(4));
        request.setMaxParticipants(10);
        request.setGenderFilter(Huddle.GenderFilter.EVERYONE);
        request.setCircleId(circle.getId());
        request.setHostUserId(joiner.getId());

        mockMvc.perform(post("/api/huddles")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hostId", is(joiner.getId().toString())));
    }
}

