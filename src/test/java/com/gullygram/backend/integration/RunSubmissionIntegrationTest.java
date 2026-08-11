package com.gullygram.backend.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gullygram.backend.dto.request.SubmitRunRequest;
import com.gullygram.backend.entity.Huddle;
import com.gullygram.backend.entity.HuddleParticipant;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.CircleMemberRepository;
import com.gullygram.backend.repository.CircleRepository;
import com.gullygram.backend.repository.HuddleParticipantRepository;
import com.gullygram.backend.repository.HuddleRepository;
import com.gullygram.backend.repository.NotificationRepository;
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

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.hamcrest.Matchers.*;

/**
 * Round-trips the POST /api/huddles/{id}/run endpoint through MockMvc to
 * cover what the Mockito-based {@code RunSubmissionServiceTest} doesn't:
 *
 * <ul>
 *   <li>All 7 {@code run_*} columns on {@code huddle_participant} actually
 *       persist via the V31 migration's mapping (this is what the
 *       leaderboard service later reads — silent column-name typos here
 *       would zero the leaderboard with no error).</li>
 *   <li>The JSON shape returned to the frontend matches the {@code
 *       RunSubmissionResponse} contract the {@code LogRunModal} consumes.</li>
 *   <li>The HTTP-level 400 / 403 paths the controller is supposed to enforce.</li>
 * </ul>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class RunSubmissionIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private HuddleRepository huddleRepository;
    @Autowired private HuddleParticipantRepository huddleParticipantRepository;
    @Autowired private CircleRepository circleRepository;
    @Autowired private CircleMemberRepository circleMemberRepository;
    @Autowired private PostRepository postRepository;
    @Autowired private NotificationRepository notificationRepository;

    private User runner;
    private User outsider;
    private Huddle huddle; // already started, runner is JOINED

    @BeforeEach
    public void setup() {
        notificationRepository.deleteAll();
        huddleParticipantRepository.deleteAll();
        huddleRepository.deleteAll();
        circleMemberRepository.deleteAll();
        circleRepository.deleteAll();
        postRepository.deleteAll();
        userRepository.deleteAll();

        runner = userRepository.save(User.builder()
                .email("runner@test.com").passwordHash("h").phone("1").status(User.UserStatus.ACTIVE).build());
        outsider = userRepository.save(User.builder()
                .email("outsider@test.com").passwordHash("h").phone("2").status(User.UserStatus.ACTIVE).build());

        huddle = huddleRepository.save(Huddle.builder()
                .creator(runner).title("Saturday Run")
                .lat(12.9716).lon(77.5946).locationName("Cubbon Park")
                // Started 30 min ago — submission window open
                .startTime(LocalDateTime.now().minusMinutes(30))
                .endTime(LocalDateTime.now().plusHours(1))
                .status(Huddle.HuddleStatus.OPEN).maxParticipants(10)
                .genderFilter(Huddle.GenderFilter.EVERYONE)
                .build());
        huddleParticipantRepository.save(HuddleParticipant.builder()
                .huddle(huddle).user(runner)
                .status(HuddleParticipant.ParticipantStatus.JOINED)
                .checkedIn(true)
                .build());
    }

    private void mockUser(User u) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(u.getId(), null, Collections.emptyList()));
    }

    // ────────────────────────────────────────────────────────────────────
    //  Happy paths — column-mapping verification (what the leaderboard reads)
    // ────────────────────────────────────────────────────────────────────

    @Test
    public void stravaPath_persistsAllSevenRunColumns() throws Exception {
        mockUser(runner);

        SubmitRunRequest req = new SubmitRunRequest();
        req.setStravaUrl("https://www.strava.com/activities/9876543210");
        req.setDistanceKm(new BigDecimal("6.2"));
        req.setDurationSeconds(1860); // 5:00/km pace

        mockMvc.perform(post("/api/huddles/" + huddle.getId() + "/run")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source", is("STRAVA_LINK")))
                .andExpect(jsonPath("$.stravaUrl", is("https://www.strava.com/activities/9876543210")))
                .andExpect(jsonPath("$.distanceKm", comparesEqualTo(6.2)))
                .andExpect(jsonPath("$.durationSeconds", is(1860)))
                .andExpect(jsonPath("$.paceSecondsPerKm", is(300)))
                .andExpect(jsonPath("$.submittedAt", notNullValue()));

        // Now verify the row was actually written through V31's column mapping —
        // this is what the leaderboard MIN(pace) / SUM(distance) queries will read.
        HuddleParticipant after = huddleParticipantRepository
                .findByHuddleIdAndUserId(huddle.getId(), runner.getId()).orElseThrow();

        assertEquals(0, after.getRunDistanceKm().compareTo(new BigDecimal("6.2")),
                "run_distance_km");
        assertEquals(1860, after.getRunDurationSeconds(), "run_duration_seconds");
        assertEquals(300, after.getRunPaceSecondsPerKm(), "run_pace_seconds_per_km");
        assertEquals(HuddleParticipant.RunSource.STRAVA_LINK, after.getRunSource(),
                "run_source enum mapping");
        assertEquals("https://www.strava.com/activities/9876543210", after.getRunStravaUrl(),
                "run_strava_url");
        assertEquals(9_876_543_210L, after.getRunStravaActivityId(),
                "run_strava_activity_id (parsed out of URL)");
        assertNotNull(after.getRunSubmittedAt(), "run_submitted_at must be set");
    }

    @Test
    public void manualPath_storesMANUALSourceAndLeavesStravaColumnsNull() throws Exception {
        mockUser(runner);

        SubmitRunRequest req = new SubmitRunRequest();
        req.setDistanceKm(new BigDecimal("5.0"));
        req.setDurationSeconds(1500); // 5:00/km

        mockMvc.perform(post("/api/huddles/" + huddle.getId() + "/run")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source", is("MANUAL")))
                .andExpect(jsonPath("$.stravaUrl").value(nullValue()))
                .andExpect(jsonPath("$.paceSecondsPerKm", is(300)));

        HuddleParticipant after = huddleParticipantRepository
                .findByHuddleIdAndUserId(huddle.getId(), runner.getId()).orElseThrow();
        assertEquals(HuddleParticipant.RunSource.MANUAL, after.getRunSource());
        assertNull(after.getRunStravaUrl(), "manual submission must not set strava_url");
        assertNull(after.getRunStravaActivityId(), "manual submission must not set strava_activity_id");
    }

    // ────────────────────────────────────────────────────────────────────
    //  HTTP-level guards
    // ────────────────────────────────────────────────────────────────────

    @Test
    public void nonParticipant_returns403() throws Exception {
        mockUser(outsider); // never joined

        SubmitRunRequest req = new SubmitRunRequest();
        req.setDistanceKm(new BigDecimal("5.0"));
        req.setDurationSeconds(1500);

        mockMvc.perform(post("/api/huddles/" + huddle.getId() + "/run")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());

        // And no row was upserted
        assertFalse(huddleParticipantRepository
                .findByHuddleIdAndUserId(huddle.getId(), outsider.getId()).isPresent());
    }

    @Test
    public void submitBeforeHuddleStarted_returns400() throws Exception {
        // Re-baseline: huddle starts in the future
        huddle.setStartTime(LocalDateTime.now().plusHours(2));
        huddle.setEndTime(LocalDateTime.now().plusHours(4));
        huddleRepository.save(huddle);

        mockUser(runner);
        SubmitRunRequest req = new SubmitRunRequest();
        req.setDistanceKm(new BigDecimal("5.0"));
        req.setDurationSeconds(1500);

        mockMvc.perform(post("/api/huddles/" + huddle.getId() + "/run")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());
    }

    @Test
    public void garbageStravaUrl_returns400_andNothingPersisted() throws Exception {
        mockUser(runner);

        SubmitRunRequest req = new SubmitRunRequest();
        req.setStravaUrl("https://example.com/run/42"); // not strava.com
        req.setDistanceKm(new BigDecimal("5.0"));
        req.setDurationSeconds(1500);

        mockMvc.perform(post("/api/huddles/" + huddle.getId() + "/run")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());

        // The runner's participant row must NOT have any run_* columns set
        HuddleParticipant unchanged = huddleParticipantRepository
                .findByHuddleIdAndUserId(huddle.getId(), runner.getId()).orElseThrow();
        assertNull(unchanged.getRunDistanceKm(), "garbage URL must not mutate distance");
        assertNull(unchanged.getRunSource(), "garbage URL must not mutate source");
        assertNull(unchanged.getRunSubmittedAt(), "garbage URL must not mutate submittedAt");
    }
}
