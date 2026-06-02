package com.gullygram.backend.service;

import com.gullygram.backend.dto.request.CreateChallengeRequest;
import com.gullygram.backend.dto.request.LogRunRequest;
import com.gullygram.backend.dto.response.ChallengeResponse;
import com.gullygram.backend.entity.Circle;
import com.gullygram.backend.entity.CircleChallenge;
import com.gullygram.backend.entity.CircleMember;
import com.gullygram.backend.entity.ChallengeRunLog;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.entity.UserProfile;
import com.gullygram.backend.repository.ChallengeRunLogRepository;
import com.gullygram.backend.repository.CircleChallengeRepository;
import com.gullygram.backend.repository.CircleMemberRepository;
import com.gullygram.backend.repository.CircleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChallengeServiceTest {

    @Mock private CircleChallengeRepository challengeRepository;
    @Mock private ChallengeRunLogRepository runLogRepository;
    @Mock private CircleRepository circleRepository;
    @Mock private CircleMemberRepository circleMemberRepository;
    @Mock private CircleService circleService;

    @InjectMocks private ChallengeService challengeService;

    private UUID circleId;
    private User owner;
    private Circle circle;

    @BeforeEach
    void setUp() {
        circleId = UUID.randomUUID();
        owner = User.builder().id(UUID.randomUUID())
                .profile(UserProfile.builder().alias("me").realName("Me").build()).build();
        circle = Circle.builder().id(circleId).name("Whitefield Runners").build();
    }

    private CreateChallengeRequest req() {
        CreateChallengeRequest r = new CreateChallengeRequest();
        r.setTitle("October Mileage");
        r.setGoalValue(new BigDecimal("100"));
        r.setStartDate(LocalDate.now());
        r.setEndDate(LocalDate.now().plusDays(20));
        r.setReward("Top 3 → medal");
        return r;
    }

    private User runner(String alias, String real) {
        return User.builder().id(UUID.randomUUID())
                .profile(UserProfile.builder().alias(alias).realName(real).build()).build();
    }

    private CircleChallenge activeChallenge() {
        return CircleChallenge.builder()
                .id(UUID.randomUUID()).circle(circle).title("Oct")
                .metric(CircleChallenge.Metric.DISTANCE)
                .goalValue(new BigDecimal("100")).collectiveGoal(new BigDecimal("200"))
                .startDate(LocalDate.now().minusDays(5)).endDate(LocalDate.now().plusDays(5))
                .status(CircleChallenge.Status.ACTIVE).createdBy(owner).build();
    }

    @Test
    void create_asMember_isForbidden() {
        when(circleRepository.findById(circleId)).thenReturn(Optional.of(circle));
        when(circleMemberRepository.findByCircleIdAndUserId(circleId, owner.getId()))
                .thenReturn(Optional.of(CircleMember.builder().role(CircleMember.CircleRole.MEMBER).build()));
        assertThrows(ResponseStatusException.class,
                () -> challengeService.createChallenge(owner, circleId, req()));
        verify(challengeRepository, never()).save(any());
    }

    @Test
    void create_asOwner_savesAndBroadcasts() {
        when(circleRepository.findById(circleId)).thenReturn(Optional.of(circle));
        when(circleMemberRepository.findByCircleIdAndUserId(circleId, owner.getId()))
                .thenReturn(Optional.of(CircleMember.builder().role(CircleMember.CircleRole.OWNER).build()));
        when(challengeRepository.save(any(CircleChallenge.class))).thenAnswer(i -> i.getArgument(0));
        when(runLogRepository.findByChallengeId(any())).thenReturn(List.of());

        ChallengeResponse res = challengeService.createChallenge(owner, circleId, req());

        assertEquals("October Mileage", res.getTitle());
        assertEquals("ACTIVE", res.getStatus());
        verify(circleService).broadcastToMembers(eq(owner), eq(circleId), any());
    }

    @Test
    void getActive_ranksByDistance_flagsTop3_andComputesProgress() {
        User a = runner("a", "Aaron");
        User b = runner("b", "Bina");
        User c = runner("c", "Chetan");
        CircleChallenge ch = activeChallenge();
        when(challengeRepository.findFirstByCircleIdAndStatusOrderByStartDateDesc(
                circleId, CircleChallenge.Status.ACTIVE)).thenReturn(Optional.of(ch));
        // Aaron 60, me 50, Bina 40, Chetan 30 → club 180
        when(runLogRepository.findByChallengeId(ch.getId())).thenReturn(List.of(
                ChallengeRunLog.builder().challenge(ch).user(a).distanceKm(new BigDecimal("60")).build(),
                ChallengeRunLog.builder().challenge(ch).user(owner).distanceKm(new BigDecimal("50")).build(),
                ChallengeRunLog.builder().challenge(ch).user(b).distanceKm(new BigDecimal("40")).build(),
                ChallengeRunLog.builder().challenge(ch).user(c).distanceKm(new BigDecimal("30")).build()));

        ChallengeResponse res = challengeService.getActiveChallenge(circleId, owner);

        assertEquals(4, res.getStandings().size());
        assertEquals("Aaron", res.getStandings().get(0).getRealName());
        assertTrue(res.getStandings().get(2).isWinner());
        assertFalse(res.getStandings().get(3).isWinner());
        assertEquals(2, res.getMyRank());
        assertEquals(50, res.getMyPct());
        assertEquals(0, new BigDecimal("180").compareTo(res.getClubTotal()));
        assertEquals(90, res.getClubPct());
    }

    @Test
    void logRun_implausiblePace_isFlaggedButStillCounts() {
        CircleChallenge ch = activeChallenge();
        when(challengeRepository.findById(ch.getId())).thenReturn(Optional.of(ch));
        when(circleMemberRepository.findByCircleIdAndUserId(circleId, owner.getId()))
                .thenReturn(Optional.of(CircleMember.builder().role(CircleMember.CircleRole.MEMBER).build()));
        when(runLogRepository.save(any(ChallengeRunLog.class))).thenAnswer(i -> i.getArgument(0));
        // after save, standings re-read — return a flagged 10km log for the caller
        when(runLogRepository.findByChallengeId(ch.getId())).thenReturn(List.of(
                ChallengeRunLog.builder().id(UUID.randomUUID()).challenge(ch).user(owner)
                        .distanceKm(new BigDecimal("10")).flagged(true).flagReason("Unusually fast pace").build()));

        LogRunRequest r = new LogRunRequest();
        r.setDistanceKm(new BigDecimal("10"));
        r.setDurationSeconds(600); // 60 s/km → way too fast → flagged

        ChallengeResponse res = challengeService.logRun(owner, circleId, ch.getId(), r);

        ArgumentCaptor<ChallengeRunLog> saved = ArgumentCaptor.forClass(ChallengeRunLog.class);
        verify(runLogRepository).save(saved.capture());
        assertTrue(saved.getValue().isFlagged(), "fast pace must be flagged");
        assertEquals(60, saved.getValue().getPaceSecondsPerKm());
        // still counts in standings
        assertEquals(0, new BigDecimal("10").compareTo(res.getMyValue()));
        assertEquals(1, res.getFlaggedRuns().size());
    }

    @Test
    void getActive_noChallenge_returnsNull() {
        when(challengeRepository.findFirstByCircleIdAndStatusOrderByStartDateDesc(
                circleId, CircleChallenge.Status.ACTIVE)).thenReturn(Optional.empty());
        assertNull(challengeService.getActiveChallenge(circleId, owner));
    }
}
