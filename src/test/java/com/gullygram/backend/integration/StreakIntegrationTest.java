package com.gullygram.backend.integration;

import com.gullygram.backend.entity.Huddle;
import com.gullygram.backend.entity.HuddleParticipant;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.HuddleParticipantRepository;
import com.gullygram.backend.repository.HuddleRepository;
import com.gullygram.backend.repository.UserRepository;
import com.gullygram.backend.repository.PostRepository;
import com.gullygram.backend.repository.CircleMemberRepository;
import com.gullygram.backend.repository.CircleRepository;
import com.gullygram.backend.repository.NotificationRepository;
import com.gullygram.backend.scheduler.StreakResetScheduler;
import com.gullygram.backend.service.StreakService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Wires together {@link StreakService} with the rest of the app to prove
 * the engine actually fires from real endpoints (the join-huddle and
 * check-in code paths). The Mockito-based unit tests pin the {@link
 * java.time.Clock} and stub the repo — here we use the live Spring context
 * + the production {@code systemClock} bean so the "tomorrow" cases are
 * simulated by backdating the persisted {@code streakLastActionDate}
 * column instead of advancing the clock.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class StreakIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private HuddleRepository huddleRepository;
    @Autowired private HuddleParticipantRepository huddleParticipantRepository;
    @Autowired private CircleRepository circleRepository;
    @Autowired private CircleMemberRepository circleMemberRepository;
    @Autowired private PostRepository postRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private StreakService streakService;
    @Autowired private StreakResetScheduler streakResetScheduler;

    private User runner;     // the user whose streak we're tracking
    private User someoneElse; // creator of the huddle, since you can't join your own huddle path is auto-joined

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
        someoneElse = userRepository.save(User.builder()
                .email("creator@test.com").passwordHash("h").phone("2").status(User.UserStatus.ACTIVE).build());
    }

    private void mockUser(User u) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(u.getId(), null, Collections.emptyList()));
    }

    /** Creates a quick-start huddle that anyone can join. */
    private Huddle anOpenHuddle() {
        return huddleRepository.save(Huddle.builder()
                .creator(someoneElse).title("Open Run")
                .lat(12.9716).lon(77.5946).locationName("Park")
                .startTime(LocalDateTime.now().plusHours(1))
                .endTime(LocalDateTime.now().plusHours(3))
                .status(Huddle.HuddleStatus.OPEN).maxParticipants(10)
                .genderFilter(Huddle.GenderFilter.EVERYONE)
                .build());
    }

    // ────────────────────────────────────────────────────────────────────
    //  RSVP + check-in wiring
    // ────────────────────────────────────────────────────────────────────

    @Test
    public void joinHuddle_ticksStreakFromZeroToOne() throws Exception {
        Huddle huddle = anOpenHuddle();
        // Pre-condition: fresh user — streak unticked (entity default is 0, last-action null).
        Integer initial = runner.getStreakCount();
        assertTrue(initial == null || initial == 0, "fresh user has no streak yet, got: " + initial);
        assertNull(runner.getStreakLastActionDate(), "fresh user has no last-action date");

        mockUser(runner);
        mockMvc.perform(post("/api/huddles/" + huddle.getId() + "/join"))
                .andExpect(status().isOk());

        User after = userRepository.findById(runner.getId()).orElseThrow();
        assertEquals(1, after.getStreakCount(), "streak should tick to 1 on first RSVP");
        assertEquals(LocalDate.now(), after.getStreakLastActionDate());
    }

    @Test
    public void rsvpThenCheckInSameDay_keepsStreakAtOne() throws Exception {
        // Create a huddle that's already started so check-in is allowed.
        Huddle huddle = huddleRepository.save(Huddle.builder()
                .creator(someoneElse).title("Live Run")
                .lat(12.9716).lon(77.5946).locationName("Park")
                .startTime(LocalDateTime.now().minusMinutes(10)) // already running
                .endTime(LocalDateTime.now().plusHours(2))
                .status(Huddle.HuddleStatus.OPEN).maxParticipants(10)
                .genderFilter(Huddle.GenderFilter.EVERYONE)
                .qrToken("qr-test-token")
                .qrExpiresAt(LocalDateTime.now().plusHours(1))
                .build());
        // Pre-RSVP the runner so they can check in (mimics what /join would do).
        huddleParticipantRepository.save(HuddleParticipant.builder()
                .huddle(huddle).user(runner)
                .status(HuddleParticipant.ParticipantStatus.JOINED).build());
        // Seed today's tick so we can verify same-day idempotence.
        streakService.tick(runner.getId());
        int countBeforeCheckIn = userRepository.findById(runner.getId()).orElseThrow().getStreakCount();
        assertEquals(1, countBeforeCheckIn);

        mockUser(runner);
        mockMvc.perform(post("/api/huddles/" + huddle.getId() + "/checkin")
                .param("token", "qr-test-token"))
                .andExpect(status().isOk());

        User after = userRepository.findById(runner.getId()).orElseThrow();
        assertEquals(1, after.getStreakCount(), "same-day check-in is idempotent");
    }

    // ────────────────────────────────────────────────────────────────────
    //  Multi-day behaviour — simulated by backdating last-action
    // ────────────────────────────────────────────────────────────────────

    @Test
    public void consecutiveDayTick_incrementsToTwo() {
        // Day 1
        streakService.tick(runner.getId());
        User day1 = userRepository.findById(runner.getId()).orElseThrow();
        assertEquals(1, day1.getStreakCount());

        // Simulate the engine running tomorrow by backdating last-action to yesterday
        day1.setStreakLastActionDate(LocalDate.now().minusDays(1));
        userRepository.save(day1);

        // Day 2 tick
        streakService.tick(runner.getId());
        User day2 = userRepository.findById(runner.getId()).orElseThrow();
        assertEquals(2, day2.getStreakCount());
        assertEquals(LocalDate.now(), day2.getStreakLastActionDate());
    }

    @Test
    public void twoDayGapWithGraceAvailable_preservesStreak() {
        // Establish a streak of 3 ending yesterday-1 (i.e. user missed exactly one day)
        runner.setStreakCount(3);
        runner.setStreakLastActionDate(LocalDate.now().minusDays(2));
        runner.setStreakGraceUsedAt(null); // never used grace
        userRepository.save(runner);

        streakService.tick(runner.getId());

        User after = userRepository.findById(runner.getId()).orElseThrow();
        assertEquals(4, after.getStreakCount(), "grace day should save the streak");
        assertEquals(LocalDate.now().minusDays(1), after.getStreakGraceUsedAt(),
                "grace marker should be set to the missed day");
    }

    @Test
    public void twoDayGapAfterGraceAlreadySpentThisWeek_resetsToOne() {
        // Streak of 5 ending 2 days ago, but grace was burned earlier this week.
        runner.setStreakCount(5);
        runner.setStreakLastActionDate(LocalDate.now().minusDays(2));
        // Use grace day from the same ISO week (today's Monday or later, before today).
        runner.setStreakGraceUsedAt(LocalDate.now()
                .with(java.time.DayOfWeek.MONDAY));
        userRepository.save(runner);

        streakService.tick(runner.getId());

        User after = userRepository.findById(runner.getId()).orElseThrow();
        assertEquals(1, after.getStreakCount(), "grace exhausted this week → fresh start");
    }

    // ────────────────────────────────────────────────────────────────────
    //  Nightly reset scheduler
    // ────────────────────────────────────────────────────────────────────

    @Test
    public void resetScheduler_zeroesUserInactiveForMoreThanTwoDays() {
        runner.setStreakCount(7);
        runner.setStreakLastActionDate(LocalDate.now().minusDays(4));
        userRepository.save(runner);

        streakResetScheduler.resetExpiredStreaks();

        User after = userRepository.findById(runner.getId()).orElseThrow();
        assertEquals(0, after.getStreakCount(), "user inactive >2 days should be zeroed");
        // The last-action date is intentionally left alone; the next tick treats them as fresh.
        assertEquals(LocalDate.now().minusDays(4), after.getStreakLastActionDate());
    }

    @Test
    public void resetScheduler_leavesRecentUsersAlone() {
        runner.setStreakCount(5);
        runner.setStreakLastActionDate(LocalDate.now().minusDays(1));
        userRepository.save(runner);

        streakResetScheduler.resetExpiredStreaks();

        User after = userRepository.findById(runner.getId()).orElseThrow();
        assertEquals(5, after.getStreakCount(), "user active yesterday should not be touched");
    }
}
